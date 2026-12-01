package com.makersacademy.acebook.repository;

import com.makersacademy.acebook.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    public Optional<User> findUserByUsername(String username);
    public Optional<User> findUserByEmail(String email);

    interface UserSearchProjection {
        Long getId();
        String getUsername();
    }

    @Query(value = """
            SELECT id, username, enabled FROM users
            WHERE similarity(username, :query) > 0.2 AND enabled IS TRUE
            ORDER BY similarity(username, :query) DESC
            """, nativeQuery = true)
    List<UserSearchProjection> fuzzySearch(@Param("query") final String query);
}
