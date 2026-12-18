package com.recruitrag.core.auth;



import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.recruitrag.core.access.Principal;


@RestController
@RequestMapping("/api/v1")
public class MeController {
    @GetMapping("/me")
    public Principal me(@AuthenticationPrincipal Principal principal){
        return principal;
    }

}
