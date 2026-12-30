package com.neo.account.service;

import com.neo.account.domain.User;
import com.neo.account.domain.UserStatus;
import com.neo.account.dto.CreateUserRequest;
import com.neo.account.dto.UpdateUserRequest;
import com.neo.account.dto.UserResponse;
import com.neo.account.repository.AccountRepository;
import com.neo.account.repository.UserRepository;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import com.neo.common.error.BankException;
import com.neo.common.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .phone(trimOrNull(request.getPhone()))
                .address(trimOrNull(request.getAddress()))
                .status(UserStatus.ACTIVE)
                .build();
        Long id = userRepository.insert(user);
        log.info("Created user id={} email={}", id, user.getEmail());
        return UserResponse.from(requireUser(id));
    }

    public UserResponse getUserById(Long id) {
        return UserResponse.from(requireUser(id));
    }

    public PageResult<UserResponse> listUsers(String search, UserStatus status, PageRequest pageRequest) {
        PageResult<User> page = userRepository.findAllPaged(search, status, pageRequest);
        return new PageResult<>(
                page.content().stream().map(UserResponse::from).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages()
        );
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User existing = requireUser(id);
        User updated = User.builder()
                .fullName(request.getFullName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .phone(trimOrNull(request.getPhone()))
                .address(trimOrNull(request.getAddress()))
                .status(request.getStatus() == null ? existing.getStatus() : request.getStatus())
                .build();
        userRepository.update(id, updated);
        log.info("Updated user id={}", id);
        return UserResponse.from(requireUser(id));
    }

    @Transactional
    public void deleteUser(Long id) {
        requireUser(id);
        long nonClosedCount = accountRepository.countNonClosedAccountsByUserId(id);
        if (nonClosedCount > 0) {
            throw new BankException(
                    HttpStatus.CONFLICT,
                    "Cannot delete user id=" + id + " because " + nonClosedCount + " active/frozen account(s) exist"
            );
        }
        long anyAccountCount = accountRepository.countAllAccountsByUserId(id);
        if (anyAccountCount > 0) {
            throw new BankException(
                    HttpStatus.CONFLICT,
                    "Cannot delete user id=" + id + " because historical closed account(s) are linked"
            );
        }
        userRepository.deleteById(id);
        log.info("Deleted user id={}", id);
    }

    private User requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private String trimOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
