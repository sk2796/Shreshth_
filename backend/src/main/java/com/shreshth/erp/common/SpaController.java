package com.shreshth.erp.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards client-side React Router routes (non-API, non-file paths) to index.html.
 */
@Controller
public class SpaController {

    @GetMapping(value = {
            "/{path:[^\\.]*}",
            "/{path:[^\\.]*}/{sub:[^\\.]*}",
            "/{path:[^\\.]*}/{sub:[^\\.]*}/{leaf:[^\\.]*}"
    })
    public String forwardSpa() {
        return "forward:/index.html";
    }
}
