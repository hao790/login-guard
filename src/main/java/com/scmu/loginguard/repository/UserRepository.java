package com.scmu.loginguard.repository;

import com.scmu.loginguard.domain.UserAccount;

import java.util.Optional;

public interface UserRepository {
    Optional<UserAccount> findByUsername(String username);
}
