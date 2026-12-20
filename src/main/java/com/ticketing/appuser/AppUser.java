package com.ticketing.appuser;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "login_id", nullable = false, unique = true, length = 50)
    private String loginId;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected AppUser() {}

    public AppUser(String loginId, String password) {
        this.loginId = loginId;
        this.password = password;
    }

    public Long getId() { return id; }

    public String getLoginId() { return loginId; }

    public String getPassword() { return password; }
}
