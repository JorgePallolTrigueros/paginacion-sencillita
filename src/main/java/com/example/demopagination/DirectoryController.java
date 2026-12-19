package com.example.demopagination;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class DirectoryController {
    private final Directory directory;

    DirectoryController(Directory directory) {
        this.directory = directory;
    }

    @GetMapping("/")
    String index(@RequestParam(defaultValue = "1") String page,
                 @RequestParam(defaultValue = "") String q,
                 @RequestParam(defaultValue = "") String disciplina, Model model) {
        var result = directory.find(page, q, disciplina);
        model.addAttribute("demo", directory.demo());
        model.addAttribute("list", result.studios());
        model.addAttribute("page", result.page());
        model.addAttribute("pages", result.links());
        model.addAttribute("pageSize", Directory.PAGE_SIZE);
        model.addAttribute("totalPages", result.totalPages());
        model.addAttribute("total", result.total());
        model.addAttribute("from", result.total() == 0 ? 0L : result.offset() + 1);
        model.addAttribute("to", result.offset() + result.studios().size());
        model.addAttribute("q", result.query());
        model.addAttribute("disciplina", result.discipline());
        model.addAttribute("disciplinas", directory.disciplines());
        return "index";
    }
}
