package com.example.InventoryETL.controller;

import com.example.InventoryETL.service.CsvTableService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;

@Controller
public class UploadController {

    @Autowired
    private CsvTableService csvTableService;

    @GetMapping("/")
    public String home() {
        return "index";
    }

    @PostMapping("/upload")
    public String uploadFile(@RequestParam("file") MultipartFile file,
                             Model model) {

        try {

            String projectPath = System.getProperty("user.dir");

            File uploadDir = new File(projectPath + File.separator + "uploads");

            if (!uploadDir.exists()) {
                uploadDir.mkdirs();
            }

            File destination = new File(uploadDir, file.getOriginalFilename());

           
            String tableName = csvTableService.createTableFromCSV(file);

          
            file.transferTo(destination);

            System.out.println("====================================");
            System.out.println("File Uploaded Successfully");
            System.out.println("Saved At : " + destination.getAbsolutePath());
            System.out.println("Table Created : " + tableName);
            System.out.println("====================================");

            model.addAttribute("message", "File Uploaded Successfully!");
            model.addAttribute("fileName", file.getOriginalFilename());
            model.addAttribute("tableName", tableName);

        } catch (Exception e) {

            e.printStackTrace();

            model.addAttribute("message", "Upload Failed!");

        }

        return "index";
    }
}