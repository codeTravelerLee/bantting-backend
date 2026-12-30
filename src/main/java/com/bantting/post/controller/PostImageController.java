package com.bantting.post.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.post.dto.ImageUploadRequest;
import com.bantting.post.dto.ImageUploadResponse;
import com.bantting.post.service.PostImageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/uploads")
@RequiredArgsConstructor
public class PostImageController {

    private final PostImageService imageService;

    @PostMapping("/post-images")
    public ImageUploadResponse prepare(
            @AuthenticationPrincipal MemberPrincipal principal, @Valid @RequestBody ImageUploadRequest request) {
        return imageService.prepareUpload(principal.memberId(), request);
    }
}
