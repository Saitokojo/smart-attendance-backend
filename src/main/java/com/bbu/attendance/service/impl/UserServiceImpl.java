package com.bbu.attendance.service.impl;

import com.bbu.attendance.clazz.entity.ClassStudent;
import com.bbu.attendance.clazz.repository.ClassStudentRepository;
import com.bbu.attendance.dto.LinkCardRequest;
import com.bbu.attendance.dto.StudentDirectoryResponse;
import com.bbu.attendance.dto.UserRequest;
import com.bbu.attendance.dto.UserResponse;
import com.bbu.attendance.entity.Role;
import com.bbu.attendance.entity.User;
import com.bbu.attendance.repository.RoleRepository;
import com.bbu.attendance.repository.UserRepository;
import com.bbu.attendance.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder; // Requires a PasswordEncoder bean in your SecurityConfig
    private final ClassStudentRepository classStudentRepository;

    @Override
    public UserResponse createUser(UserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new RuntimeException("Email already in use");
        }

        Role role = roleRepository.findById(request.roleId())
                .orElseThrow(() -> new RuntimeException("Role not found"));

        User user = User.builder()
                .name(request.name())
                .email(request.email())
                .phone(request.phone())
                .studentCode(request.studentCode())
                .employeeCode(request.employeeCode())
                .passwordHash(passwordEncoder.encode(request.password())) // Hash the password
                .role(role)
                .status("ACTIVE")
                .build();

        User savedUser = userRepository.save(user);
        return mapToResponse(savedUser);
    }

    @Override
    public UserResponse getUserByEmail(String email) {
        User user = userRepository.findByIdentifier(email)
                .or(() -> userRepository.findByEmail(email))
                .orElseThrow(() -> new RuntimeException("User not found"));
        return mapToResponse(user);
    }

    @Override
    @Transactional
    public UserResponse linkMyCard(LinkCardRequest request, String principalIdentifier) {
        User user = userRepository.findByIdentifier(principalIdentifier)
                .or(() -> userRepository.findByEmail(principalIdentifier))
                .orElseThrow(() -> new RuntimeException("រកមិនឃើញគណនីនិស្សិត!"));

        String normalizedCode = request.studentCode().trim().toUpperCase();
        if (!normalizedCode.equalsIgnoreCase(user.getStudentCode()) && userRepository.existsByStudentCode(normalizedCode)) {
            throw new IllegalArgumentException("អត្តលេខកាត " + normalizedCode + " ត្រូវបានភ្ជាប់ជាមួយគណនីផ្សេងរួចហើយ!");
        }

        user.setStudentCode(normalizedCode);
        if (request.name() != null && !request.name().isBlank()) user.setName(request.name().trim());
        if (request.dateOfBirth() != null && !request.dateOfBirth().isBlank()) user.setDateOfBirth(request.dateOfBirth().trim());
        if (request.faculty() != null && !request.faculty().isBlank()) user.setFaculty(request.faculty().trim());
        if (request.degree() != null && !request.degree().isBlank()) user.setDegree(request.degree().trim());
        if (request.major() != null && !request.major().isBlank()) user.setMajor(request.major().trim());

        return mapToResponse(userRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentDirectoryResponse> getStudentsDirectory(String query, String requesterEmail) {
        User requester = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() -> new RuntimeException("រកមិនឃើញគណនីអ្នកប្រើប្រាស់!"));
        String roleName = requester.getRole().getName();
        String normalizedQuery = (query == null || query.isBlank()) ? null : query.trim().toLowerCase();

        if ("ADMIN".equals(roleName)) {
            List<User> allStudents = userRepository.findByRoleName("STUDENT");
            Map<Long, List<StudentDirectoryResponse.EnrolledClassSummary>> enrollmentsByStudent =
                    classStudentRepository.findAllWithClassAndTeacher().stream()
                            .collect(Collectors.groupingBy(
                                    cs -> cs.getStudent().getId(),
                                    Collectors.mapping(this::toClassSummary, Collectors.toList())
                            ));

            return allStudents.stream()
                    .filter(student -> matchesQuery(student, normalizedQuery))
                    .map(student -> toStudentDirectoryResponse(
                            student,
                            enrollmentsByStudent.getOrDefault(student.getId(), List.of())
                    ))
                    .toList();
        }

        if ("TEACHER".equals(roleName)) {
            List<ClassStudent> teacherEnrollments = classStudentRepository.findByTeacherId(requester.getId());
            Map<Long, User> teacherStudents = new LinkedHashMap<>();
            Map<Long, List<StudentDirectoryResponse.EnrolledClassSummary>> enrollmentsByStudent = new LinkedHashMap<>();

            for (ClassStudent cs : teacherEnrollments) {
                User student = cs.getStudent();
                if (!matchesQuery(student, normalizedQuery)) {
                    continue;
                }
                teacherStudents.putIfAbsent(student.getId(), student);
                enrollmentsByStudent.computeIfAbsent(student.getId(), k -> new ArrayList<>())
                        .add(toClassSummary(cs));
            }

            return teacherStudents.values().stream()
                    .map(student -> toStudentDirectoryResponse(
                            student,
                            enrollmentsByStudent.getOrDefault(student.getId(), List.of())
                    ))
                    .toList();
        }

        throw new AccessDeniedException("អ្នកពុំមានសិទ្ធិមើលបញ្ជីសិស្សឡើយ!");
    }

    private boolean matchesQuery(User student, String normalizedQuery) {
        if (normalizedQuery == null) {
            return true;
        }
        return (student.getName() != null && student.getName().toLowerCase().contains(normalizedQuery))
                || (student.getStudentCode() != null && student.getStudentCode().toLowerCase().contains(normalizedQuery))
                || (student.getEmail() != null && student.getEmail().toLowerCase().contains(normalizedQuery));
    }

    private StudentDirectoryResponse.EnrolledClassSummary toClassSummary(ClassStudent cs) {
        return new StudentDirectoryResponse.EnrolledClassSummary(
                cs.getClassEntity().getId(),
                cs.getClassEntity().getCode(),
                cs.getClassEntity().getName(),
                cs.getClassEntity().getTeacher().getName(),
                cs.getStatus()
        );
    }

    private StudentDirectoryResponse toStudentDirectoryResponse(
            User student,
            List<StudentDirectoryResponse.EnrolledClassSummary> enrolledClasses) {
        return new StudentDirectoryResponse(
                student.getId(),
                student.getName(),
                student.getEmail(),
                student.getPhone(),
                student.getStudentCode(),
                student.getStatus(),
                enrolledClasses
        );
    }

    // Helper method to convert Entity to DTO
    private UserResponse mapToResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getStudentCode(),
                user.getEmployeeCode(),
                user.getRole().getName(),
                user.getStatus(),
                user.getDateOfBirth(),
                user.getFaculty(),
                user.getDegree(),
                user.getMajor()
        );
    }
}