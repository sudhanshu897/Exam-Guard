package com.examguard.cbt.dto.auth;

public class AuthResponse {
    private String token;
    private String type = "Bearer";
    private Long id;
    private String username;
    private String email;
    private String fullName;

    public AuthResponse(String token, Long id, String username, String email, String fullName) {
        this.token = token;
        this.id = id;
        this.username = username;
        this.email = email;
        this.fullName = fullName;
    }

    public String getToken()    { return token; }
    public String getType()     { return type; }
    public Long getId()         { return id; }
    public String getUsername() { return username; }
    public String getEmail()    { return email; }
    public String getFullName() { return fullName; }
}
