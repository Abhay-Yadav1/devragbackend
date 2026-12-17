package com.example.ragcorebackend.mapper;

import com.example.ragcorebackend.model.RepositoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RepositoryMapper {

    void insertRepository(RepositoryEntity repo);

    List<RepositoryEntity> findByUserId(@Param("userId") Long userId);

    RepositoryEntity findByIdAndUserId(@Param("id") String id, @Param("userId") Long userId);

    void updateIngestionStatus(
            @Param("id") String id,
            @Param("status") String status,
            @Param("filesIndexed") Integer filesIndexed,
            @Param("chunksIndexed") Integer chunksIndexed,
            @Param("errorMessage") String errorMessage
    );

    int deleteByIdAndUserId(@Param("id") String id, @Param("userId") Long userId);
}