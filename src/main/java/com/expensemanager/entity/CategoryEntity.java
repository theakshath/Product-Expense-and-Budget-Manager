package com.expensemanager.entity;

import jakarta.persistence.*;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "categories")
public class CategoryEntity {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "name_normalized", nullable = false, length = 80)
    private String nameNormalized;

    @Column(nullable = false, length = 10)
    private String type; // EXPENSE, INCOME, BOTH

    @Column(name = "color_hex", nullable = false, length = 7)
    private String colorHex;

    @Column(name = "default_category", nullable = false)
    private boolean defaultCategory;

    @PrePersist
    @PreUpdate
    void normalize() {
        if (id == null) id = UUID.randomUUID();
        if (name != null) {
            name = name.trim();
            nameNormalized = name.toLowerCase(Locale.ROOT);
        }
        if (type != null) {
            type = type.trim().toUpperCase(Locale.ROOT);
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UserEntity getUser() { return user; }
    public void setUser(UserEntity user) { this.user = user; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNameNormalized() { return nameNormalized; }
    public void setNameNormalized(String nameNormalized) { this.nameNormalized = nameNormalized; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }
    public boolean isDefaultCategory() { return defaultCategory; }
    public void setDefaultCategory(boolean defaultCategory) { this.defaultCategory = defaultCategory; }
}
