package com.college.lostfound.service;

import static org.junit.jupiter.api.Assertions.*;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.dto.SubmissionCreateRequest;
import com.college.lostfound.exception.ApiException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Requires the SQL fixtures in a disposable MySQL 8 database. Test writes and files roll back. */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@Transactional
class MySqlWorkflowTest {
    @Autowired PublicService publicApi;
    @Autowired SubmissionService submissions;
    @Autowired InventoryService inventory;
    @Autowired FileStorageService files;

    @Test
    void publicDirectoryAndMediaFollowCustody() throws Exception {
        var date = LocalDate.now().minusDays(1);
        var form =
                new SubmissionCreateRequest(
                        "Integration Test Watch",
                        2L,
                        "",
                        "Silver",
                        "Silver analog test watch.",
                        "Private test detail",
                        "Library",
                        date,
                        "10:30",
                        "Demo Finder",
                        "",
                        "Library",
                        "+91-00000-00005",
                        2L,
                        true);
        byte[] photo = new ClassPathResource("demo/seed-4.jpg").getContentAsByteArray();
        var file = new MockMultipartFile("images", "watch.jpg", "image/jpeg", photo);
        var saved = publicApi.createSubmission(form, List.of(file, file));
        Long id = (Long) saved.get("id");
        var pending = submissions.get(id);
        assertEquals("SUBMITTED", pending.getStatus());
        assertEquals(2, pending.getImages().size());
        String path = pending.getImages().get(0).getFilePath();
        assertNotNull(files.read(path, true));
        assertThrows(ApiException.class, () -> files.read(path, false));
        var request =
                new Requests.ConfirmReceiptRequest(
                        1L,
                        2L,
                        date.atTime(11, 0),
                        true,
                        form.description(),
                        "Internal",
                        "",
                        false);
        var item = submissions.confirmReceipt(1L, id, request);
        assertEquals("RECEIVED", item.getStatus());
        assertTrue(item.getItemCode().matches("ITEM-\\d{6,}"));
        assertThrows(ApiException.class, () -> publicApi.getItem(item.getItemCode()));
        inventory.changeStatus(1L, item.getItemId(), "publish");
        assertEquals(2L, publicApi.getItem(item.getItemCode()).getResponsibleAdmin().getAdminId());
        assertNotNull(files.read(path, false));
        inventory.move(1L, item.getItemId(), new Requests.MoveRequest(2L, "Move to library."));
        var returned =
                inventory.markReturned(
                        1L,
                        item.getItemId(),
                        new Requests.ReturnItemRequest(
                                "Demo Recipient", "", 2L, date, "11:30", "", true));
        assertEquals("RETURNED", returned.getStatus());
        assertThrows(ApiException.class, () -> publicApi.getItem(item.getItemCode()));
        assertThrows(ApiException.class, () -> files.read(path, false));
        assertNotNull(files.read(path, true));
        var savedItem = inventory.get(item.getItemCode());
        assertEquals(date.atTime(11, 0), savedItem.getReceivedAt());
        assertEquals(date.atTime(11, 30), savedItem.getReturnedAt());
        var history = inventory.history(item.getItemId());
        assertEquals(1, history.getReturns().size());
        assertEquals(
                "RETURNED",
                history.getCustody().get(history.getCustody().size() - 1).getActionType());
        assertTrue(
                history.getActivity().stream()
                        .anyMatch(row -> "ITEM_RETURNED".equals(row.getActionType())));
        assertTrue(
                inventory.history(item.getItemId()).getCustody().stream()
                        .anyMatch(r -> "STORAGE_MOVED".equals(r.getActionType())));
    }
}
