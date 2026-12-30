package com.bantting.post.repository;

import com.bantting.post.model.PostRevision;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostRevisionRepository extends JpaRepository<PostRevision, Long> {

    Optional<PostRevision> findFirstByPostIdOrderByIdDesc(Long postId);
}
