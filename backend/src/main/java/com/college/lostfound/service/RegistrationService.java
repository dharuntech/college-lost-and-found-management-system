package com.college.lostfound.service;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.entity.*;
import com.college.lostfound.enums.ItemStatus;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/** Shared write path for counter intake and confirmed submissions. Caller owns the transaction. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class RegistrationService {
    private final Rules rules;
    private final FoundItemRepository items;
    private final ItemImageRepository images;
    private final CustodyLogRepository custody;
    private final ItemCodeService codes;
    private final FileStorageService storage;
    private final ActivityLogService activity;

    public FoundItem register(
            Long actor,
            Requests.ItemRequest input,
            FoundItemSubmission source,
            List<MultipartFile> photos) {
        LocalDateTime when =
                Rules.receipt(input.receiptConfirmed(), input.receivedAt(), input.foundDate());
        if (source != null && !input.receivedByAdminId().equals(source.getSelectedAdminId())) {
            throw ApiException.conflict(
                    "The recipient differs from the submission. Correct the submission before"
                        + " confirming.");
        }
        if (source != null
                && source.getFoundTime() != null
                && !source.getFoundTime().isEmpty()
                && when.isBefore(
                        source.getFoundDate()
                                .atTime(java.time.LocalTime.parse(source.getFoundTime())))) {
            throw ApiException.badRequest("Receipt time must not be earlier than the time found.");
        }
        rules.activeCategory(input.categoryId());
        AdminUser receiver = rules.custodian(input.receivedByAdminId());
        StorageLocation location = rules.activeStorage(input.storageLocationId());
        FoundItem item = new FoundItem();
        item.setSourceSubmissionId(source == null ? null : source.getId());
        item.setItemCode(codes.nextItemCode());
        item.setReceivedAt(when);
        item.setReceivedByAdminId(receiver.getId());
        item.setStatus(ItemStatus.RECEIVED);
        applyDetails(item, input);
        items.saveAndFlush(item);
        Long id = item.getId();
        if (source != null) {
            var originals = images.findBySubmissionIdOrderByIdAsc(source.getId());
            if (originals.isEmpty() || originals.size() > 5)
                throw ApiException.conflict("A receipt requires one to five photographs.");
            originals.forEach(image -> image.setItemId(id));
            images.saveAllAndFlush(originals);
        } else {
            storage.attach(id, null, photos, false);
        }
        log(
                item,
                actor,
                "RECEIPT_CONFIRMED",
                null,
                null,
                "Physical receipt by " + receiver.getFullName() + " at " + when + ".");
        activity.log(
                actor,
                "ITEM_ID_CREATED",
                "FOUND_ITEM",
                id,
                "Assigned permanent ID " + item.getItemCode() + ".");
        activity.log(
                actor,
                "ITEM_REGISTERED",
                "FOUND_ITEM",
                id,
                item.getItemCode()
                        + " registered"
                        + (source == null
                                ? " at the counter."
                                : " from " + source.getSubmissionReference() + "."));
        log(
                item,
                actor,
                "STORAGE_ASSIGNED",
                null,
                location.getId(),
                "Secured in " + location.getLocationCode() + ".");
        if (Boolean.TRUE.equals(input.publish())) publish(item, actor);
        return item;
    }

    static void applyDetails(FoundItem item, Requests.ItemRequest input) {
        if (input.publicDescription().trim().length() < 10)
            throw ApiException.badRequest("Enter a public description of at least 10 characters.");
        item.setItemName(input.itemName().trim());
        item.setCategoryId(input.categoryId());
        item.setBrand(PublicService.nvl(input.brand()).trim());
        item.setColour(PublicService.nvl(input.colour()).trim());
        item.setPublicDescription(input.publicDescription().trim());
        item.setPrivateDescription(PublicService.nvl(input.privateDescription()).trim());
        item.setFoundLocation(input.foundLocation().trim());
        item.setFoundDate(input.foundDate());
        item.setResponsibleAdminId(input.receivedByAdminId());
        item.setStorageLocationId(input.storageLocationId());
    }

    public void publish(FoundItem item, Long actor) {
        if (item.getStatus() != ItemStatus.RECEIVED)
            throw ApiException.conflict("Only an unpublished, received item can be published.");
        rules.custodian(item.getResponsibleAdminId());
        rules.activeStorage(item.getStorageLocationId());
        if (images.countByItemId(item.getId()) < 1)
            throw ApiException.conflict("Attach a photograph before publishing.");
        item.setStatus(ItemStatus.AVAILABLE);
        item.setPublishedAt(LocalDateTime.now());
        items.saveAndFlush(item);
        log(item, actor, "ITEM_PUBLISHED", null, null, "Published in Found Items.");
    }

    public void log(
            FoundItem item,
            Long actor,
            String action,
            Long previous,
            Long next,
            String description) {
        CustodyLog log = new CustodyLog();
        log.setItemId(item.getId());
        log.setPerformedByAdminId(actor);
        // Custody shows the physical lifecycle state. The audit stream records the operation.
        log.setActionType(
                switch (action) {
                    case "RECEIPT_CONFIRMED" -> "RECEIVED";
                    case "ITEM_RETURNED" -> "RETURNED";
                    case "ITEM_ARCHIVED" -> "ARCHIVED";
                    default -> action;
                });
        log.setPreviousLocationId(previous);
        log.setNewLocationId(next);
        log.setDescription(description);
        custody.saveAndFlush(log);
        activity.log(
                actor,
                action,
                "FOUND_ITEM",
                item.getId(),
                item.getItemCode() + " — " + description);
    }
}
