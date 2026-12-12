package pl.grupanet.eakademik.seed;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import pl.grupanet.eakademik.authentication.Email;
import pl.grupanet.eakademik.authentication.UserAlreadyExistsException;
import pl.grupanet.eakademik.authentication.repositories.UserRepository;
import pl.grupanet.eakademik.register.UserRegistrationService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class StartupUsersSeederTest {

    @Mock
    private UserRegistrationService userRegistrationService;

    private StartupUsersSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new StartupUsersSeeder(userRegistrationService);
    }

    @Test
    void shouldSeedAllDefaultStaffAndResidents() {
        assertThatCode(() -> seeder.run()).doesNotThrowAnyException();

        verify(userRegistrationService, times(3))
                .registerStaff(any(), any(), any(), any(), any());
        verify(userRegistrationService, times(3))
                .registerResident(any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldSkipExistingUserAndStillSeedRemainingUsers() {
        Email existingEmail = new Email("staff1@e-akademik.pl");
        doThrow(new UserAlreadyExistsException(existingEmail))
                .when(userRegistrationService)
                .registerStaff(eq(existingEmail), any(), any(), any(), any());

        assertThatCode(() -> seeder.run()).doesNotThrowAnyException();

        verify(userRegistrationService, times(3))
                .registerStaff(any(), any(), any(), any(), any());
        verify(userRegistrationService, times(3))
                .registerResident(any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldNotFailWhenAllSeededUsersAlreadyExist() {
        UserAlreadyExistsException alreadyExists =
                new UserAlreadyExistsException(new Email("existing@e-akademik.pl"));
        doThrow(alreadyExists)
                .when(userRegistrationService)
                .registerStaff(any(), any(), any(), any(), any());
        doThrow(alreadyExists)
                .when(userRegistrationService)
                .registerResident(any(), any(), any(), any(), any(), any());

        assertThatCode(() -> seeder.run()).doesNotThrowAnyException();

        verify(userRegistrationService, times(3))
                .registerStaff(any(), any(), any(), any(), any());
        verify(userRegistrationService, times(3))
                .registerResident(any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldPropagateUnexpectedExceptions() {
        doThrow(new IllegalStateException("Database unavailable"))
                .when(userRegistrationService)
                .registerStaff(any(), any(), any(), any(), any());

        assertThatThrownBy(() -> seeder.run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Database unavailable");
    }

    @Nested
    @SpringBootTest
    class StartupUsersSeederIntegrationTest {

        @Autowired
        private StartupUsersSeeder realSeeder;

        @Autowired
        private UserRepository userRepository;

        @Test
        void shouldRemainIdempotentWhenExecutedAgainAgainstRealDatabase() {
            List<String> expectedEmails = List.of(
                    "staff1@e-akademik.pl",
                    "staff2@e-akademik.pl",
                    "staff3@e-akademik.pl",
                    "resident1@e-akademik.pl",
                    "resident2@e-akademik.pl",
                    "resident3@e-akademik.pl"
            );

            for (String email : expectedEmails) {
                assertThat(userRepository.existsByEmail(new Email(email))).isTrue();
            }

            assertThatCode(() -> realSeeder.run()).doesNotThrowAnyException();

            for (String email : expectedEmails) {
                assertThat(userRepository.existsByEmail(new Email(email))).isTrue();
            }
        }
    }
}
