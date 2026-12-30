package com.bantting.chat.repository;

import com.bantting.chat.model.ChatReadCursor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatReadCursorRepository extends JpaRepository<ChatReadCursor, ChatReadCursor.Key> {}
