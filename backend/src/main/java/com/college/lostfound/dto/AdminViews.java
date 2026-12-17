package com.college.lostfound.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Administrative response payloads. These may contain private data and are never cached publicly.
 */
public final class AdminViews {

    private AdminViews() {}

    @Data
    public static class ImageAdminView {
        private Long id;
        private String filePath;
        private String url;
        private String originalFilename;
        private Integer fileSize;
    }

    @Data
    public static class SubmissionView {
        private Long id;
        private String submissionReference;
        private String finderName;
        private String finderRegisterNumber;
        private String finderDepartment;
        private String finderPhone;
        private String itemName;
        private Long categoryId;
        private String categoryName;
        private String brand;
        private String colour;
        private String description;
        private String identifyingDetails;
        private String foundLocation;
        private String foundDate;
        private String foundTime;
        private Long selectedAdminId;
        private String adminName;
        private Boolean adminActive;
        private String status;
        private String internalNotes;
        private String rejectionReason;
        private LocalDateTime submittedAt;
        private LocalDateTime receivedConfirmationAt;
        private Integer imageCount;
        private String coverImage;
        private String coverImageUrl;
        private Long itemId;
        private String itemCode;
        private Long lostReportId;
        private LinkedLostReportView linkedLostReport;
        private List<ImageAdminView> images;
    }

    @Data
    public static class LinkedLostReportView {
        private Long reportId;
        private String reportReference;
        private String itemName;
        private String categoryName;
        private String description;
        private String lostLocation;
        private String lostDate;
        private String lostTime;
        private String privateIdentifyingDetails;
        private String ownerName;
        private String ownerReference;
        private String status;
        private String photoUrl;
    }

    @Data
    public static class ItemAdminView {
        private Long id;
        private String itemCode;
        private Long sourceSubmissionId;
        private String submissionReference;
        private String itemName;
        private Long categoryId;
        private String categoryName;
        private String brand;
        private String colour;
        private String publicDescription;
        private String privateDescription;
        private String foundLocation;
        private String foundDate;
        private Long receivedByAdminId;
        private String receivedByName;
        private Long responsibleAdminId;
        private String adminName;
        private Long storageLocationId;
        private String locationCode;
        private String storageBuilding;
        private String storageFloor;
        private String storageRoom;
        private String storageCabinet;
        private String storageShelf;
        private String storageLocker;
        private String storageBox;
        private String status;
        private LocalDateTime receivedAt;
        private LocalDateTime publishedAt;
        private LocalDateTime returnedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private Integer imageCount;
        private String coverImage;
        private String coverImageUrl;
        private List<ImageAdminView> images;
        private ItemHistoryView history;
    }

    @Data
    public static class ItemHistoryView {
        private List<CustodyView> custody;
        private List<ReturnView> returns;
        private List<ActivityView> activity;
    }

    @Data
    public static class CustodyView {
        private Long id;
        private String actionType;
        private String description;
        private LocalDateTime eventTimestamp;
        private String performedBy;
        private String previousLocation;
        private String newLocation;
        private String itemCode;
    }

    @Data
    public static class ReturnView {
        private Long id;
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String categoryName;
        private String receivingPersonName;
        private String receivingRegisterNumber;
        private String receivingDepartment;
        private String receivingPhone;
        private String idCardPhotoPath;
        private String idCardPhotoUrl;
        private String qrCodeData;
        private Boolean idCardVerified;
        private Long handedOverByAdminId;
        private String handedOverByName;
        private String handoverDate;
        private String handoverTime;
        private String notes;
        private LocalDateTime createdAt;
        private String foundDate;
        private String foundLocation;
        private String coverImage;
        private String coverImageUrl;
        private Boolean latest;
    }

    @Data
    public static class ActivityView {
        private Long id;
        private Long adminUserId;
        private String adminName;
        private String actionType;
        private String entityType;
        private String entityId;
        private String description;
        private LocalDateTime timestamp;
    }

    @Data
    public static class StorageView {
        private Long id;
        private String locationCode;
        private String building;
        private String floor;
        private String room;
        private String cabinet;
        private String shelf;
        private String locker;
        private String box;
        private String description;
        private Boolean active;
        private LocalDateTime createdAt;
        private Integer itemCount;
    }

    @Data
    public static class StorageItemView {
        private Long id;
        private String itemCode;
        private String itemName;
        private String status;
        private String foundDate;
        private String adminName;
        private String categoryName;
    }

    @Data
    public static class StorageHistoryView {
        private Long id;
        private String actionType;
        private String description;
        private LocalDateTime eventTimestamp;
        private String performedBy;
        private String itemCode;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class StorageDetail extends StorageView {
        private List<StorageItemView> items;
        private List<StorageHistoryView> history;
    }

    @Data
    public static class DirectoryView {
        private Long id;
        private String adminCode;
        private String fullName;
        private String email;
        private String role;
        private Boolean active;
        private LocalDateTime createdAt;
        private String department;
        private String designation;
        private String phoneNumber;
        private String officialEmail;
        private String building;
        private String floor;
        private String cabinNumber;
        private String officeHours;
        private Boolean publicContactEnabled;
        private Integer itemCount;
        private Integer availableCount;
        private Integer pendingCount;
        private List<StorageItemView> items;
    }

    @Data
    public static class CategoryAdminView {
        private Long id;
        private String categoryName;
        private String description;
        private Boolean active;
        private LocalDateTime createdAt;
        private Integer itemCount;
        private Integer availableCount;
        private Integer submissionCount;
    }

    @Data
    public static class ProfileView {
        private Long id;
        private String adminCode;
        private String fullName;
        private String email;
        private String role;
        private Boolean active;
        private String department;
        private String designation;
        private String phoneNumber;
        private String officialEmail;
        private String building;
        private String floor;
        private String cabinNumber;
        private String officeHours;
        private Boolean publicContactEnabled;
    }

    @Data
    public static class PageResult<T> {
        private List<T> items;
        private int page;
        private int pageSize;
        private long total;
        private int totalPages;
    }

    @Data
    public static class AdminRegistrationResult {
        private Long itemId;
        private String itemCode;
        private String status;
    }

    @Data
    public static class ReturnResult {
        private Long itemId;
        private String itemCode;
        private String status;
    }
}
