package team.anonyms.athletelink.authservice.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.authservice.entity.code.PasswordResetCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {
    Optional<PasswordResetCode> findByUserId(UUID userId);

    @Transactional
    void deleteByUserId(UUID userId);

    @Transactional
    @Modifying
    @Query("DELETE FROM PasswordResetCode vc WHERE vc.expiration < :now")
    void deleteAllByExpirationBefore(Instant now);
}
