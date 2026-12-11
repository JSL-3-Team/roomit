package com.roomit.roomit.test.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.test.domain.TestEntity;
import com.roomit.roomit.test.exception.TestErrorCode;
import com.roomit.roomit.test.repository.TestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TestService {

    private final TestRepository testRepository;

    public List<TestEntity> findAll() {
        return testRepository.findAll(Sort.by("id"));
    }

    public TestEntity findById(Long id) {
        return testRepository.findById(id)
                .orElseThrow(() -> new BusinessException(TestErrorCode.TEST_NOT_FOUND));
    }

    @Transactional
    public TestEntity create(String name) {
        return testRepository.save(new TestEntity(name));
    }
}
