package com.snowvictor.renthousebackend.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.SysDictQueryDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysDict;
import com.snowvictor.renthousebackend.modules.system.service.SysDictService;
import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * <p>
 * 数据字典表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "系统字典管理")
@RestController
@RequestMapping("/dict")
@RequiredArgsConstructor
public class SysDictController {

    private final SysDictService sysDictService;

    @Operation(summary = "字典分页查询")
    @SaCheckRole("ADMIN")
    @GetMapping("/page")
    public Result<IPage<SysDict>> page(SysDictQueryDTO queryDTO) {
        return Result.success(sysDictService.pageDict(queryDTO));
    }

    @Operation(summary = "新增字典类型", description = "创建顶级字典分类(parent_id=0)")
    @SaCheckRole("ADMIN")
    @PostMapping("/type")
    @OperLog(module = "字典管理", operation = "新增字典类型")
    public Result<Void> saveType(@RequestBody SysDict sysDict) {
        // 字典类型必须有 code 和 name
        if (sysDict.getCode() == null || sysDict.getCode().trim().isEmpty()) {
            return Result.badRequest("字典编码不能为空");
        }
        if (sysDict.getName() == null || sysDict.getName().trim().isEmpty()) {
            return Result.badRequest("字典名称不能为空");
        }

        // 强制设置为顶级字典
        sysDict.setParentId(0L);

        // 规范化 Code (小写 + 去空格)
        sysDict.setCode(sysDict.getCode().trim().toLowerCase());

        // 字典类型的 value 应该为空
        sysDict.setValue(null);

        sysDictService.save(sysDict);
        sysDictService.clearCache(sysDict.getCode());
        return Result.success();
    }

    @Operation(summary = "新增字典项", description = "在指定字典类型下添加字典项")
    @SaCheckRole("ADMIN")
    @PostMapping
    @OperLog(module = "字典管理", operation = "新增字典项")
    public Result<Void> save(@RequestBody SysDict sysDict) {
        if (sysDict.getCode() == null || sysDict.getCode().trim().isEmpty()) {
            return Result.badRequest("字典编码不能为空");
        }
        if (sysDict.getName() == null || sysDict.getName().trim().isEmpty()) {
            return Result.badRequest("字典名称不能为空");
        }

        // 规范化 Code (小写 + 去空格)
        sysDict.setCode(sysDict.getCode().trim().toLowerCase());

        // 如果没有指定 parentId，检查是新增字典类型还是字典项
        if (sysDict.getParentId() == null) {
            sysDict.setParentId(0L); // 默认为顶级字典类型
        }

        sysDictService.save(sysDict);
        sysDictService.clearCache(sysDict.getCode());
        return Result.success();
    }

    @Operation(summary = "修改字典项")
    @SaCheckRole("ADMIN")
    @PutMapping
    @OperLog(module = "字典管理", operation = "修改字典项")
    public Result<Void> update(@RequestBody SysDict sysDict) {
        if (sysDict.getId() == null) {
            return Result.badRequest("字典ID不能为空");
        }
        if (sysDict.getCode() == null || sysDict.getCode().trim().isEmpty()) {
            return Result.badRequest("字典编码不能为空");
        }
        // 1. 获取旧数据以清理旧缓存
        SysDict oldDict = sysDictService.getById(sysDict.getId());
        if (oldDict == null) {
            return Result.notFound("字典项不存在");
        }

        // 2. 规范化 Code
        if (sysDict.getCode() != null) {
            sysDict.setCode(sysDict.getCode().trim().toLowerCase());
        }

        // 3. 更新
        sysDictService.updateById(sysDict);

        // 4. 清理缓存 (旧 Code 和 新 Code)
        if (oldDict.getCode() != null) {
            sysDictService.clearCache(oldDict.getCode());
        }
        if (sysDict.getCode() != null && !sysDict.getCode().equals(oldDict.getCode())) {
            sysDictService.clearCache(sysDict.getCode());
        }
        
        return Result.success();
    }

    @Operation(summary = "删除字典项")
    @SaCheckRole("ADMIN")
    @DeleteMapping("/{id}")
    @OperLog(module = "字典管理", operation = "删除字典项")
    public Result<Void> remove(@PathVariable Long id) {
        SysDict dict = sysDictService.getById(id);
        if (dict != null) {
            sysDictService.removeById(id);
            sysDictService.clearCache(dict.getCode());
        }
        return Result.success();
    }

    @Operation(summary = "根据编码获取字典列表")
    @GetMapping({"/list/{code}", "/children/{code}"})
    public Result<List<DictItemVO>> listByCode(@PathVariable String code) {
        return Result.success(sysDictService.listByCode(code));
    }
}
