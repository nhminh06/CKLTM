package com.exam.rmi;

import java.io.Serializable;

public class UserDTO implements Serializable {
    private static final long serialVersionUID = 2L;

    private int id;
    private String username;
    private String fullName;
    private String role;
    private String token;

    public UserDTO() {
    }

    public UserDTO(int id, String username, String fullName, String role) {
        this(id, username, fullName, role, null);
    }

    public UserDTO(int id, String username, String fullName, String role, String token) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
        this.token = token;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}
