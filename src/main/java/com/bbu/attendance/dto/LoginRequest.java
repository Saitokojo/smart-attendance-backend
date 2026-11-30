package com.bbu.attendance.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginRequest {

    @NotBlank(message = "Email ឬអត្តលេខនិស្សិតមិនអាចទទេបានទេ")
    private String email; // អាចប្រើ Email ឬ Student ID (ឧ. TB00081)

    @NotBlank(message = "Password មិនអាចទទេបានទេ")
    private String password;
}