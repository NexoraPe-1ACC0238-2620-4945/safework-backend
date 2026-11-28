package com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories;
import com.nexorape.safework.service.iam.domain.model.entities.AccountChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AccountChallengeRepository extends JpaRepository<AccountChallenge,String> {}
