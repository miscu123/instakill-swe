package com.instakill.funnyfy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/funnyfy {"text": "..."} -> {"text": "...funnier..."}
 */
@RestController
@RequestMapping("/api/funnyfy")
public class FunnyfyRestController {

    private final FunnyfyService funnyfyService;

    public FunnyfyRestController(FunnyfyService funnyfyService) {
        this.funnyfyService = funnyfyService;
    }

    @PostMapping
    public FunnyfyResponse funnyfy(@Valid @RequestBody FunnyfyRequest request) {
        return new FunnyfyResponse(funnyfyService.makeFunnier(request.text()));
    }

    public record FunnyfyRequest(@NotBlank @Size(max = 1000) String text) {
    }

    public record FunnyfyResponse(String text) {
    }
}
