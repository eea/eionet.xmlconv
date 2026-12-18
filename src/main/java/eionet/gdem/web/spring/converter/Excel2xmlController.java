package eionet.gdem.web.spring.converter;

import eionet.gdem.Constants;
import eionet.gdem.Properties;
import eionet.gdem.http.UrlNotAllowedException;
import eionet.gdem.http.UrlWhitelist;
import eionet.gdem.XMLConvException;
import eionet.gdem.conversion.ConversionService;
import eionet.gdem.conversion.ConversionServiceIF;
import eionet.gdem.dto.ConversionResultDto;
import eionet.gdem.dto.ConvertedFileDto;
import eionet.gdem.services.MessageService;
import eionet.gdem.utils.Utils;
import eionet.gdem.utils.cdr.UrlUtils;
import eionet.gdem.web.spring.schemas.IRootElemDao;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.validation.Valid;
import java.util.ArrayList;
import java.util.List;

/**
 *
 *
 */
@Slf4j
@Controller
@RequestMapping("/converter")
public class Excel2xmlController {

    private MessageService messageService;
    private IRootElemDao rootElemDao;

    @Autowired
    public Excel2xmlController(MessageService messageService, IRootElemDao rootElemDao) {
        this.messageService = messageService;
        this.rootElemDao = rootElemDao;
    }

    @GetMapping("/excel2xml")
    public String excel2xml(@ModelAttribute("form") Excel2xmlForm form, @ModelAttribute("conversionLog") String conversionLog, Model model) {
        if (form != null) {
            form.setSplit("all");
        }
        model.addAttribute("form", form);
        model.addAttribute("conversionLog", conversionLog);
        return "/converter/excel2xml";
    }

    @PostMapping("/excel2xml")
    public String excel2xmlSubmit(@ModelAttribute("form") @Valid Excel2xmlForm form,
                                  Model model, BindingResult bindingResult, HttpSession session,
                                  HttpServletRequest request) throws UrlNotAllowedException {

        String ticket = (String) session.getAttribute(Constants.TICKET_ATT);

        String url = form.getUrl();
        String split = form.getSplit();
        String sheet = form.getSheet();
        boolean showConversionLog = form.isConversionLog();

        new Excel2xmlValidator().validate(form, bindingResult);
        if (bindingResult.hasErrors()) {
            return "/converter/excel2xml";
        }
        UrlWhitelist.checkUnlessAuthenticated(request, url);

        // get request parameters
        try {
            ConversionServiceIF cs = new ConversionService();
            cs.setTicket(ticket);
            cs.setTrustedMode(true);
            ConversionResultDto conversionResult = null;
            // execute conversion
            if ("split".equals(split)) {
                conversionResult = cs.convertDD_XML(url, true, sheet);
            } else {
                conversionResult = cs.convertDD_XML(url, true, null);
            }
            List<String> conversionLinks = new ArrayList<>();
            for (ConvertedFileDto dto : conversionResult.getConvertedFiles()) {
                // TODO add an utility
                conversionLinks.add("//" + Properties.appHost + "/" + Properties.contextPath + "/tmp/" + UrlUtils.getFileName(dto.getFilePath()));
            }
            model.addAttribute("conversionLinks", conversionLinks);
            String conversionLog = conversionResult.getConversionLogAsHtml();
            if (!Utils.isNullStr(conversionLog)) {
                form.setConversionLog(true);
                model.addAttribute("conversionLog", conversionLog);
            } else {
                form.setConversionLog(false);
            }
            model.addAttribute("form", form);
        } catch (XMLConvException e) {
            throw new RuntimeException("Error testing conversion: " + e.getMessage());
        }
        return "/converter/excel2xml";
    }

}
