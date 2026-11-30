package com.proy.kchada.models;

public class RegisterRequest {

    private final String fullName;
    private final String email;
    private final String password;
    private final String confirmPassword;

    public RegisterRequest(
            String fullName,
            String email,
            String password,
            String confirmPassword) {

        this.fullName = fullName;
        this.email = email;
        this.password = password;
        this.confirmPassword = confirmPassword;
    }
}