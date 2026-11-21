package com.restaurant.app.modules.company.internal;

import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/public/verticals")
class PublicVerticalController {

    private final CompanyPublicApi companyPublicApi;

    PublicVerticalController(CompanyPublicApi companyPublicApi) {
        this.companyPublicApi = companyPublicApi;
    }

    @GetMapping
    public ResponseEntity<List<VerticalProfileDto>> listAvailableVerticals() {
        return ResponseEntity.ok(companyPublicApi.listVerticalProfiles());
    }
}
