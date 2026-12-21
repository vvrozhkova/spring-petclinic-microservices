package org.springframework.samples.petclinic.appointments.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import org.springframework.core.style.ToStringCreator;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "appointments")
@Schema(description = "Забронированная или отменённая запись к ветеринару")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Идентификатор записи; генерируется сервисом", example = "1", accessMode = Schema.AccessMode.READ_ONLY)
    private Integer id;

    @Column(name = "vet_id", nullable = false)
    @Schema(description = "Идентификатор ветеринара", example = "1")
    private int vetId;

    @Column(name = "owner_id", nullable = false)
    @Schema(description = "Идентификатор владельца", example = "1")
    private int ownerId;

    @Column(name = "pet_id", nullable = false)
    @Schema(description = "Идентификатор питомца", example = "1")
    private int petId;

    @Column(name = "vet_name", length = 255)
    @Schema(description = "Отображаемое имя ветеринара", example = "James Carter")
    private String vetName;

    @Column(name = "pet_name", length = 255)
    @Schema(description = "Отображаемое имя питомца", example = "Leo")
    private String petName;

    @Column(name = "pet_type", length = 255)
    @Schema(description = "Отображаемое название типа питомца", example = "cat")
    private String petType;

    @Column(name = "owner_name", length = 255)
    @Schema(description = "Отображаемое имя владельца", example = "George Franklin")
    private String ownerName;

    @Column(name = "appointment_date", nullable = false)
    @Schema(description = "Дата записи в формате yyyy-MM-dd", example = "2026-12-21")
    private LocalDate appointmentDate;

    @Column(name = "appointment_time", nullable = false, length = 5)
    @Schema(description = "Время записи в формате HH:mm", example = "10:30")
    private String appointmentTime;

    @Column(name = "description", length = 500)
    @Schema(description = "Описание записи (до 500 символов)", example = "Ежегодная вакцинация")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Schema(description = "Статус записи", example = "BOOKED", accessMode = Schema.AccessMode.READ_ONLY)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @Column(name = "created_at", nullable = false)
    @Schema(description = "Время создания, назначенное сервисом", example = "2026-12-21T09:15:00", accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (status == null) {
            status = AppointmentStatus.BOOKED;
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public int getVetId() {
        return vetId;
    }

    public void setVetId(int vetId) {
        this.vetId = vetId;
    }

    public int getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(int ownerId) {
        this.ownerId = ownerId;
    }

    public int getPetId() {
        return petId;
    }

    public void setPetId(int petId) {
        this.petId = petId;
    }

    public String getVetName() {
        return vetName;
    }

    public void setVetName(String vetName) {
        this.vetName = vetName;
    }

    public String getPetName() {
        return petName;
    }

    public void setPetName(String petName) {
        this.petName = petName;
    }

    public String getPetType() {
        return petType;
    }

    public void setPetType(String petType) {
        this.petType = petType;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public void setAppointmentDate(LocalDate appointmentDate) {
        this.appointmentDate = appointmentDate;
    }

    public String getAppointmentTime() {
        return appointmentTime;
    }

    public void setAppointmentTime(String appointmentTime) {
        this.appointmentTime = appointmentTime;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return new ToStringCreator(this)
            .append("id", this.id)
            .append("vetId", this.vetId)
            .append("vetName", this.vetName)
            .append("ownerId", this.ownerId)
            .append("ownerName", this.ownerName)
            .append("petId", this.petId)
            .append("petName", this.petName)
            .append("petType", this.petType)
            .append("appointmentDate", this.appointmentDate)
            .append("appointmentTime", this.appointmentTime)
            .append("description", this.description)
            .append("status", this.status)
            .toString();
    }
}
