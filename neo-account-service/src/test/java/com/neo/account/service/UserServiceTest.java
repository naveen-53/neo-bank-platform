package com.neo.account.service;

import com.neo.account.domain.User;
import com.neo.account.domain.UserStatus;
import com.neo.account.dto.CreateUserRequest;
import com.neo.account.repository.AccountRepository;
import com.neo.account.repository.UserRepository;
import com.neo.common.error.BankException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void createUser_normalizesEmailAndReturnsUser() {
        User saved = User.builder()
                .id(1L)
                .fullName("Priya Kapoor")
                .email("priya@example.com")
                .status(UserStatus.ACTIVE)
                .build();

        when(userRepository.insert(any(User.class))).thenReturn(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(saved));

        var response = userService.createUser(CreateUserRequest.builder()
                .fullName(" Priya Kapoor ")
                .email("PRIYA@EXAMPLE.COM")
                .build());

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getEmail()).isEqualTo("priya@example.com");
    }

    @Test
    void deleteUser_blocksWhenNonClosedAccountsExist() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).build()));
        when(accountRepository.countNonClosedAccountsByUserId(1L)).thenReturn(1L);

        assertThatThrownBy(() -> userService.deleteUser(1L))
                .isInstanceOf(BankException.class)
                .hasMessageContaining("active/frozen");
    }

    @Test
    void deleteUser_deletesWhenNoAccountsLinked() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(User.builder().id(2L).build()));
        when(accountRepository.countNonClosedAccountsByUserId(2L)).thenReturn(0L);
        when(accountRepository.countAllAccountsByUserId(2L)).thenReturn(0L);

        userService.deleteUser(2L);
        verify(userRepository).deleteById(2L);
    }
}
