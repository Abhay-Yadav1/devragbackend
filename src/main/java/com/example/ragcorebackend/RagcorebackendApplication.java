package com.example.ragcorebackend;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.ragcorebackend.mapper")
public class RagcorebackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(RagcorebackendApplication.class, args);
    }
}
