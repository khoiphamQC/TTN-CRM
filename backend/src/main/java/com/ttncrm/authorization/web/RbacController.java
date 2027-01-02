package com.ttncrm.authorization.web;

import com.ttncrm.authorization.application.RbacService;
import com.ttncrm.authorization.web.RbacDtos.MyPermissionsResponse;
import com.ttncrm.authorization.web.RbacDtos.RbacMatrixResponse;
import com.ttncrm.authorization.web.RbacDtos.UpdateRbacMatrixRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rbac")
public class RbacController {

    private final RbacService rbacService;

    public RbacController(RbacService rbacService) {
        this.rbacService = rbacService;
    }

    @GetMapping("/matrix")
    public RbacMatrixResponse getMatrix() {
        return rbacService.getMatrix();
    }

    @PutMapping("/matrix")
    public RbacMatrixResponse updateMatrix(@Valid @RequestBody UpdateRbacMatrixRequest request) {
        return rbacService.updateMatrix(request);
    }

    @PostMapping("/matrix/reset")
    public RbacMatrixResponse resetMatrix() {
        return rbacService.resetMatrix();
    }

    @GetMapping("/my-permissions")
    public MyPermissionsResponse getMyPermissions() {
        return rbacService.getMyPermissions();
    }
}
