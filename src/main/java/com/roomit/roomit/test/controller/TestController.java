package com.roomit.roomit.test.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.test.controller.dto.TestCreateRequest;
import com.roomit.roomit.test.controller.dto.TestResponse;
import com.roomit.roomit.test.service.TestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/test")
@RequiredArgsConstructor
public class TestController {

    private final TestService testService;

    @GetMapping
    public ApiResponse<List<TestResponse>> findAll() {
        List<TestResponse> data = testService.findAll().stream().map(TestResponse::from).toList();
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", data);
    }

    @GetMapping("/{id}")
    public ApiResponse<TestResponse> findById(@PathVariable("id") Long id) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                TestResponse.from(testService.findById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TestResponse>> create(@Valid @RequestBody TestCreateRequest request) {
        TestResponse data = TestResponse.from(testService.create(request.name()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "생성에 성공했습니다.", data));
    }
}
