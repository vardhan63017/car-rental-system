package com.rentaly.auth.dto;

/**
 * Safe representation of the logged-in user (no password).
 */
public class UserProfileDto {

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String role;
    private java.time.LocalDateTime createdAt;
    private Boolean drivingLicenseVerified;
    private String drivingLicensePath;

    public UserProfileDto() {
    }

    public UserProfileDto(Long id, String fullName, String email, String phone,
                          String role, java.time.LocalDateTime createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.createdAt = createdAt;
    }

    public UserProfileDto(Long id, String fullName, String email, String phone,
                          String role, java.time.LocalDateTime createdAt,
                          Boolean drivingLicenseVerified, String drivingLicensePath) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.createdAt = createdAt;
        this.drivingLicenseVerified = drivingLicenseVerified;
        this.drivingLicensePath = drivingLicensePath;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public java.time.LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(java.time.LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Boolean getDrivingLicenseVerified() {
        return drivingLicenseVerified;
    }

    public void setDrivingLicenseVerified(Boolean drivingLicenseVerified) {
        this.drivingLicenseVerified = drivingLicenseVerified;
    }

    public String getDrivingLicensePath() {
        return drivingLicensePath;
    }

    public void setDrivingLicensePath(String drivingLicensePath) {
        this.drivingLicensePath = drivingLicensePath;
    }
}
