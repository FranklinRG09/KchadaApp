package com.proy.kchada.models;

public class AuthResponse {

    private String token;
    private String tokenType;
    private long expiresIn;
    private UserInfo user;

    public String getToken() {
        return token;
    }

    public String getTokenType() {
        return tokenType;
    }

    public long getExpiresIn() {
        return expiresIn;
    }

    public UserInfo getUser() {
        return user;
    }

    public static class UserInfo {

        private String id;
        private String fullName;
        private String email;
        private String role;

        public String getId() {
            return id;
        }

        public String getFullName() {
            return fullName;
        }

        public String getEmail() {
            return email;
        }

        public String getRole() {
            return role;
        }
    }
}