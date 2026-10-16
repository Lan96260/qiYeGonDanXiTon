package com.example.qiyegongdan.service;

import com.example.qiyegongdan.entity.Attachment;
import com.example.qiyegongdan.entity.Ticket;
import com.example.qiyegongdan.entity.User;
import com.example.qiyegongdan.exception.BusinessException;
import com.example.qiyegongdan.repository.AttachmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** 附件上传/下载存储服务 */
@Service
public class FileStorageService {

    private final Path uploadDir;
    private final AttachmentRepository attachmentRepository;
    private final OperationLogService logService;

    public FileStorageService(@Value("${app.upload-dir}") String uploadDir,
                              @Value("${app.upload-max-mb}") long maxMb,
                              AttachmentRepository attachmentRepository,
                              OperationLogService logService) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.attachmentRepository = attachmentRepository;
        this.logService = logService;
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建上传目录: " + this.uploadDir, e);
        }
    }

    public Attachment store(MultipartFile file, Ticket ticket, User uploader) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null
                ? "unnamed" : file.getOriginalFilename());
        if (original.contains("..")) {
            throw new BusinessException("非法文件名: " + original);
        }
        String storedName = UUID.randomUUID().toString() + "_" + original;
        try {
            Path target = uploadDir.resolve(storedName).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new BusinessException("非法的文件路径");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BusinessException("文件保存失败: " + e.getMessage());
        }
        Attachment attachment = new Attachment();
        attachment.setTicket(ticket);
        attachment.setUploader(uploader);
        attachment.setFileName(original);
        attachment.setStoredName(storedName);
        attachment.setContentType(file.getContentType());
        attachment.setSize(file.getSize());
        attachmentRepository.save(attachment);
        logService.log(uploader, "UPLOAD_ATTACHMENT", "TICKET", ticket.getId(),
                "上传附件: " + original + " (" + ticket.getTicketNo() + ")");
        return attachment;
    }

    public Attachment get(Long id) {
        return attachmentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "附件不存在"));
    }

    public Resource load(String storedName) {
        try {
            Path file = uploadDir.resolve(storedName).normalize();
            if (!file.startsWith(uploadDir) || !Files.exists(file)) {
                throw new BusinessException(404, "文件不存在");
            }
            return new UrlResource(file.toUri());
        } catch (IOException e) {
            throw new BusinessException("读取文件失败: " + e.getMessage());
        }
    }
}