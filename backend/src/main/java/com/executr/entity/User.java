package com.executr.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.executr.util.UuidV7Generator;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data
@Table(
    name = "users",
    indexes = {
        @Index(name = "idx_users_active_last_attempt", columnList = "active, last_attempt_at")
    }
)
public class User implements UserDetails {
    @Id
    @Column(columnDefinition = "BINARY(16)", updatable = false, nullable = false)
    private UUID id = UuidV7Generator.generate();

    @Column(unique = true, nullable = false)
    private String profileUsername;

    @Column(unique = true, nullable = false)
    private String email;

    private String password;

    private String location;

    private String firstName;

    private String lastName;

    private String avatarUrl;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private int streak = 0;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    public enum Role {
        USER,
        ADMIN
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.USER;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private UserStats stats;

    @PrePersist
    protected void ensureUuidV7() {
        if (this.id == null) {
            this.id = UuidV7Generator.generate();
        }
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    /**
     * Marks user active and updates daily streak based on previous attempt date.
     */
    public void recordAttempt(LocalDateTime attemptTime) {
        LocalDateTime now = attemptTime != null ? attemptTime : LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        if (this.lastAttemptAt == null) {
            this.streak = 1;
        } else {
            LocalDate lastDate = this.lastAttemptAt.toLocalDate();
            if (lastDate.equals(today)) {
                if (this.streak <= 0) {
                    this.streak = 1;
                }
            } else if (lastDate.plusDays(1).equals(today)) {
                this.streak = Math.max(1, this.streak + 1);
            } else {
                this.streak = 1;
            }
        }

        this.lastAttemptAt = now;
        this.active = true;
    }

    // ========================================================================
    // Spring Security UserDetails Methods
    // ========================================================================

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return id.toString();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}