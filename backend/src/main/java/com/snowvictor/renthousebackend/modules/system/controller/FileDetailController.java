package com.snowvictor.renthousebackend.modules.system.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.FileUploadDTO;
import com.snowvictor.renthousebackend.modules.system.enums.FileBusinessTypeEnum;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import com.snowvictor.renthousebackend.modules.system.vo.FileBusinessTypeVO;
import com.snowvictor.renthousebackend.modules.system.vo.FileUploadVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Tag(name = "文件上传接口", description = "基于 x-file-storage 的通用文件上传接口")
@RestController
@RequestMapping("/api/file")
public class FileDetailController {

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private FileUploadService fileUploadService;

    // ==================== 推荐使用：带业务标识的上传接口 ====================

    /**
     * 带业务标识的文件上传（推荐）
     */
    @Operation(summary = "【推荐】带业务标识的文件上传",
               description = "支持业务分类、文件校验、自动生成缩略图等功能")
    @PostMapping("/upload-business")
    public Result<FileUploadVO> uploadWithBusiness(
            @Parameter(description = "上传文件", required = true)
            @RequestParam("file") MultipartFile file,

            @Parameter(description = "业务类型", example = "HOUSE_IMAGE", required = true)
            @RequestParam("businessType") FileBusinessTypeEnum businessType,

            @Parameter(description = "业务对象ID", example = "123456")
            @RequestParam(value = "objectId", required = false) String objectId,

            @Parameter(description = "业务对象类型", example = "house")
            @RequestParam(value = "objectType", required = false) String objectType,

            @Parameter(description = "自定义文件名")
            @RequestParam(value = "customFilename", required = false) String customFilename
    ) {
        FileUploadDTO uploadDTO = new FileUploadDTO();
        uploadDTO.setBusinessType(businessType);
        uploadDTO.setObjectId(objectId);
        uploadDTO.setObjectType(objectType);
        uploadDTO.setCustomFilename(customFilename);

        FileUploadVO result = fileUploadService.uploadWithBusiness(file, uploadDTO);
        return Result.success(result);
    }

    /**
     * 获取所有业务类型
     */
    @Operation(summary = "获取所有支持的业务类型")
    @GetMapping("/business-types")
    public Result<List<FileBusinessTypeVO>> getBusinessTypes() {
        List<FileBusinessTypeVO> types = Arrays.stream(FileBusinessTypeEnum.values())
                .map(type -> FileBusinessTypeVO.builder()
                        .code(type.name())
                        .description(type.getDescription())
                        .pathPrefix(type.getPathPrefix())
                        .generateThumbnail(type.isGenerateThumbnail())
                        .maxSize(type.getMaxSize())
                        .maxSizeMB(type.getMaxSize() / 1024 / 1024)
                        .allowedTypes(type.getAllowedTypes())
                        .build())
                .collect(Collectors.toList());
        return Result.success(types);
    }

    // ==================== 兼容旧接口 ====================


    /**
     * 简单文件上传（兼容旧版）
     */
    @Deprecated
    @Operation(summary = "简单文件上传（已废弃，建议使用 /upload-business）")
    @PostMapping("/upload")
    public FileInfo upload(
            @Parameter(description = "上传文件", required = true)
            MultipartFile file
    ) {
        return fileStorageService.of(file).upload();
    }

    /**
     * 上传文件返回 URL（兼容旧版）
     */
    @Deprecated
    @Operation(summary = "上传文件返回URL（已废弃）")
    @PostMapping("/upload2")
    public String upload2(
            @Parameter(description = "上传文件", required = true)
            MultipartFile file
    ) {
        FileInfo fileInfo = fileStorageService.of(file)
                .setPath("upload/")
                .setSaveFilename("image.jpg")
                .setObjectId("0")
                .setObjectType("0")
                .putAttr("role", "admin")
                .upload();

        return fileInfo == null ? "上传失败！" : fileInfo.getUrl();
    }

    /**
     * 上传图片 + 生成缩略图（兼容旧版）
     */
    @Deprecated
    @Operation(summary = "上传图片生成缩略图（已废弃）")
    @PostMapping("/upload-image")
    public FileInfo uploadImage(
            @Parameter(description = "图片文件", required = true)
            MultipartFile file
    ) {
        return fileStorageService.of(file)
                .image(img -> img.size(1000, 1000))
                .thumbnail(th -> th.size(200, 200))
                .upload();
    }

    /**
     * 上传到指定存储平台（兼容旧版）
     */
    @Deprecated
    @Operation(summary = "上传到指定平台（已废弃）")
    @PostMapping("/upload-platform")
    public FileInfo uploadPlatform(
            @Parameter(description = "上传文件", required = true)
            MultipartFile file
    ) {
        return fileStorageService.of(file)
                .setPlatform("aliyun-oss-1")
                .upload();
    }

    /**
     * 从 HttpServletRequest 上传（兼容旧版）
     */
    @Deprecated
    @Operation(summary = "从Request上传（已废弃）")
    @PostMapping("/upload-request")
    public FileInfo uploadRequest(HttpServletRequest request) {
        return fileStorageService.of(request).upload();
    }
}
