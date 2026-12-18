package eionet.gdem.web.spring.projects;

import eionet.acl.SignOnException;
import eionet.gdem.services.MessageService;
import eionet.gdem.services.projects.export.ProjectImportValidator;
import eionet.gdem.services.projects.export.ProjectImportWrapper;
import eionet.gdem.services.projects.export.ProjectStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;

/**
 *
 */
@Controller
@RequestMapping("/projects/import")
public class ProjectsImportController {

    private final ProjectStorageService projectStorageService;

    @Autowired
    private ProjectImportValidator projectImportValidator;

    @Autowired
    private MessageService messageService;

    @Autowired
    public ProjectsImportController(ProjectStorageService projectStorageService) {
        this.projectStorageService = projectStorageService;
    }

    @GetMapping
    public String importProjectForm(Model model, HttpSession httpSession) throws SignOnException {
        ProjectsAccess.checkAdmin(httpSession, messageService);
        ProjectImportWrapper fileWrapper = new ProjectImportWrapper();
        model.addAttribute("fileWrapper", fileWrapper);
        return "projects/import";
    }

    @PostMapping
    public String importProjectSubmit(@ModelAttribute ProjectImportWrapper fileWrapper, BindingResult result, RedirectAttributes redirectAttributes, HttpSession httpSession) throws SignOnException {
        ProjectsAccess.checkAdmin(httpSession, messageService);
        Integer projectId = projectStorageService.importProject(fileWrapper);
        return "redirect:/projects";
    }

}
