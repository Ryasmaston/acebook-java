package com.makersacademy.acebook.repository;

import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    @Query("""
            select f from Friendship f
            where (f.requester = :a and f.addressee = :b)
               or (f.requester = :b and f.addressee = :a)
            """)
    Optional<Friendship> findBetween(@Param("a") User a, @Param("b") User b);

    @Query("""
            select f from Friendship f
            where f.status = com.makersacademy.acebook.model.Friendship.Status.ACCEPTED
              and (f.requester = :user or f.addressee = :user)
            """)
    List<Friendship> findAcceptedFor(@Param("user") User user);
    List<Friendship> findByAddresseeAndStatus(User addressee, Friendship.Status status);
    List<Friendship> findByRequesterAndStatus(User requester, Friendship.Status status);
}