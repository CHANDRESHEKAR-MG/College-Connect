package com.collegeconnect.repository;

import com.collegeconnect.entity.UserAccount;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByLoginIdentifier(String loginIdentifier);

    Optional<UserAccount> findByLoginIdentifierIgnoreCase(String loginIdentifier);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from UserAccount account where upper(account.loginIdentifier) = upper(:loginIdentifier)")
    Optional<UserAccount> findByLoginIdentifierIgnoreCaseForUpdate(@Param("loginIdentifier") String loginIdentifier);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from UserAccount account where account.id = :accountId")
    Optional<UserAccount> findByIdForUpdate(@Param("accountId") Long accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from UserAccount account where account.loginIdentifier = :loginIdentifier")
    Optional<UserAccount> findByLoginIdentifierForUpdate(@Param("loginIdentifier") String loginIdentifier);
}
