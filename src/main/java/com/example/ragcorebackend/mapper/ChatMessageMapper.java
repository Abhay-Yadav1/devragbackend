package com.example.ragcorebackend.mapper;

import com.example.ragcorebackend.model.ChatMessageEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChatMessageMapper {

    void insertMessage(ChatMessageEntity message);

    List<ChatMessageEntity> findByRepoIdAndUserId(
            @Param("repoId") String repoId,
            @Param("userId") Long userId
    );
}