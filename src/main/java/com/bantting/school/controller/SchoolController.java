package com.bantting.school.controller;

import com.bantting.school.dto.CampusResponse;
import com.bantting.school.service.SchoolService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/schools")
public class SchoolController {

    private final SchoolService schoolService;

    @GetMapping("/{schoolCode}/campuses")
    public List<CampusResponse> getCampuses(@PathVariable String schoolCode) {
        return schoolService.getCampuses(schoolCode);
    }
}
