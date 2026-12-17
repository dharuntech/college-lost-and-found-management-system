package com.college.lostfound.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

/** Public (unauthenticated) response payloads. No private data is ever included. */
public final class PublicViews {

    private PublicViews() {}

    @Data
    public static class AdminContact {
        private String adminCode;
        private Long adminId;
        private String fullName;
        private String department;
        private String designation;
        private String phoneNumber;
        private String email;
        private String building;
        private String floor;
        private String cabinNumber;
        private String officeHours;
    }

    @Data
    public static class ItemCard {
        private Long id;
        private String itemCode;
        private String itemName;
        private String brand;
        private String colour;
        private String publicDescription;
        private String foundLocation;
        private String foundDate;
        private String status;
        private LocalDateTime publishedAt;
        private Long categoryId;
        private String categoryName;
        private String coverImageUrl;
        private Integer imageCount;
        private AdminContact responsibleAdmin;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ItemDetail extends ItemCard {
        private String categoryDescription;
        private List<ImageView> images;
    }

    @Data
    public static class ImageView {
        private Long id;
        private String url;
    }

    @Data
    public static class Category {
        private Long id;
        private String categoryName;
        private String description;
        private Integer itemCount;
    }

    @Data
    public static class AdminListItem {
        private Long adminId;
        private String adminCode;
        private String fullName;
        private String department;
        private String designation;
        private String phoneNumber;
        private String email;
        private String building;
        private String floor;
        private String cabinNumber;
        private String officeHours;
        private Integer itemCount;
    }
}
