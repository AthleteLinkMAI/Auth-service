package team.anonyms.athletelink.authservice.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import team.anonyms.athletelink.authservice.dto.service.kafka.UserToDelete;
import team.anonyms.athletelink.authservice.entity.UserCredentials;
import team.anonyms.athletelink.authservice.repository.BanRepository;
import team.anonyms.athletelink.authservice.repository.EmailVerificationCodeRepository;
import team.anonyms.athletelink.authservice.repository.JwtRefreshTokenRepository;
import team.anonyms.athletelink.authservice.repository.PasswordResetCodeRepository;
import team.anonyms.athletelink.authservice.repository.UserCredentialsRepository;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserCredentialsServiceTest {
    @Mock
    private KafkaProducerService kafkaProducerService;
    @Mock
    private BanService banService;
    @Mock
    private UserCredentialsRepository userCredentialsRepository;
    @Mock
    private JwtRefreshTokenRepository jwtRefreshTokenRepository;
    @Mock
    private EmailVerificationCodeRepository emailVerificationCodeRepository;
    @Mock
    private PasswordResetCodeRepository passwordResetCodeRepository;
    @Mock
    private BanRepository banRepository;
    @Mock
    private BCryptPasswordEncoder passwordEncoder;

    @InjectMocks
    private UserCredentialsService service;

    @Test
    void deletesEverythingThatReferencesTheAccountBeforeTheAccountItself() {
        UUID userId = UUID.randomUUID();
        UserCredentials userCredentials = UserCredentials.builder().userId(userId).build();
        when(userCredentialsRepository.findById(userId)).thenReturn(Optional.of(userCredentials));

        service.deleteUser(userId);

        InOrder order = inOrder(jwtRefreshTokenRepository, emailVerificationCodeRepository,
                passwordResetCodeRepository, banRepository, userCredentialsRepository, kafkaProducerService);
        order.verify(jwtRefreshTokenRepository).deleteAllByUserCredentials(userCredentials);
        order.verify(emailVerificationCodeRepository).deleteByUserId(userId);
        order.verify(passwordResetCodeRepository).deleteByUserId(userId);
        order.verify(banRepository).deleteById(userId);
        order.verify(userCredentialsRepository).delete(userCredentials);
        order.verify(kafkaProducerService).sendUserToDelete(new UserToDelete(userId));
    }

    @Test
    void doesNothingWhenTheAccountDoesNotExist() {
        UUID userId = UUID.randomUUID();
        when(userCredentialsRepository.findById(userId)).thenReturn(Optional.empty());

        service.deleteUser(userId);

        verify(userCredentialsRepository, never()).delete(any());
        verifyNoInteractions(jwtRefreshTokenRepository, emailVerificationCodeRepository,
                passwordResetCodeRepository, banRepository, kafkaProducerService);
    }
}
