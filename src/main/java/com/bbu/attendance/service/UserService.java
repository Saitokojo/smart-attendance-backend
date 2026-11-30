package com.bbu.attendance.service;

import com.bbu.attendance.dto.LinkCardRequest;
import com.bbu.attendance.dto.StudentDirectoryResponse;
import com.bbu.attendance.dto.UserRequest;
import com.bbu.attendance.dto.UserResponse;

import java.util.List;

public interface UserService {
    UserResponse createUser(UserRequest request);
    UserResponse getUserByEmail(String email);
    UserResponse linkMyCard(LinkCardRequest request, String principalIdentifier);
    List<StudentDirectoryResponse> getStudentsDirectory(String query, String requesterEmail);
}