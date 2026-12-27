package org.drda.passport.contractor;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.drda.passport.common.IndiaTime;

@Entity
@Table(name = "contractors")
public class Contractor {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private String nameTamil;

    private String registrationNumber;

    private String contractorClass;

    private boolean active = true;

    /** Printed in the QR code. It never changes, so a printed card stays valid. */
    @Column(updatable = false, columnDefinition = "char(16)")
    private String passportCode = newCode();

    private LocalDateTime createdAt = IndiaTime.now();

    /** 8 random bytes, written as 16 letters and numbers. SecureRandom cannot be predicted. */
    private static String newCode() {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().withUpperCase().formatHex(bytes);
    }

    public String getPassportCode() {
        return passportCode;
    }

    /** In groups of four, so that people can read and type it. */
    public String getPrintedCode() {
        return passportCode.replaceAll("(.{4})(?!$)", "$1-");
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNameTamil() {
        return nameTamil;
    }

    public void setNameTamil(String nameTamil) {
        this.nameTamil = nameTamil;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getContractorClass() {
        return contractorClass;
    }

    public void setContractorClass(String contractorClass) {
        this.contractorClass = contractorClass;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
