package com.rent.generator;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.engine.FreemarkerTemplateEngine;

import java.io.File;
import java.nio.file.Paths;
import java.util.Collections;

/**
 * MyBatis-Plus 代码生成器
 *
 * 使用说明：
 *  1. 修改 DB_URL / USERNAME / PASSWORD 为你本地的数据库配置
 *  2. 在 main 方法里选择要生成的模块
 *  3. 右键运行 main 方法，生成完后刷新工程即可看到代码
 */
public class MpCodeGenerator {

    /**
     * ================== 1. 数据库配置 ==================
     */
    private static final String DB_URL = "jdbc:mysql://192.168.18.133:3308/rent_house_db"
            + "?useSSL=false&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai";
    private static final String USERNAME = "root";
    private static final String PASSWORD = "123456";

    /**
     * ================== 2. 包 & 路径配置 ==================
     */
    private static final String PARENT_PACKAGE = "com.snowvictor.renthousebackend.modules";

    private static final String AUTHOR = "MoYuan";

    public static void main(String[] args) {
        // ==== 按模块生成 ====
        generate(Module.SYSTEM);
        generate(Module.HOUSE);
        generate(Module.APPOINTMENT);
        generate(Module.AGREEMENT);
        generate(Module.BILL);
        generate(Module.REPAIR);
        generate(Module.MESSAGE);
    }

    private static void generate(Module module) {
        String projectPath = System.getProperty("user.dir");
        String outputDir = Paths.get(projectPath, "src", "main", "java").toString();
        String xmlOutputDir = Paths.get(projectPath, "src", "main", "resources",
                "mapper", module.getModuleName()).toString();

        File xmlDir = new File(xmlOutputDir);
        if (!xmlDir.exists()) {
            xmlDir.mkdirs();
        }

        System.out.println("=== 开始生成模块：" + module.getModuleName()
                + "，表：" + String.join(", ", module.getTables()) + " ===");

        FastAutoGenerator.create(DB_URL, USERNAME, PASSWORD)
                .globalConfig(builder -> builder
                        .author(AUTHOR)
                        .outputDir(outputDir)
                        .commentDate("yyyy-MM-dd")
                        .disableOpenDir()
                )
                .packageConfig(builder -> builder
                        .parent(PARENT_PACKAGE)
                        .moduleName(module.getModuleName())
                        .entity("entity")
                        .mapper("mapper")
                        .service("service")
                        .serviceImpl("service.impl")
                        .controller("controller")
                        .pathInfo(Collections.singletonMap(OutputFile.xml, xmlOutputDir))
                )
                .strategyConfig(builder -> {
                    builder.addInclude(module.getTables());

                    // 只有非系统表才去掉前缀
                    if (module.getTablePrefixes() != null && module.getTablePrefixes().length > 0) {
                        builder.addTablePrefix(module.getTablePrefixes());
                    }

                    builder.entityBuilder()
                            .enableLombok()
                            .enableChainModel()
                            .enableTableFieldAnnotation();

                    builder.mapperBuilder()
                            .enableMapperAnnotation()
                            .formatMapperFileName("%sMapper")
                            .formatXmlFileName("%sMapper");

                    builder.serviceBuilder()
                            .formatServiceFileName("%sService")
                            .formatServiceImplFileName("%sServiceImpl");

                    builder.controllerBuilder()
                            .enableRestStyle()
                            .formatFileName("%sController");
                })
                .templateEngine(new FreemarkerTemplateEngine())
                .execute();

        System.out.println("=== 模块 " + module.getModuleName() + " 生成完成 ===");
    }

    private enum Module {
        /**
         * 系统模块：保留 sys_ 前缀
         * 生成：SysUser, SysDict, SysLog, FileDetail
         */
        SYSTEM("system",
                new String[]{"sys_user", "sys_dict", "sys_log", "file_detail"},
                new String[]{}),  // 不去掉前缀，保留 Sys

        /**
         * 房源模块
         * 生成：House, HouseImage, HouseComment, UserCollection, BrowsingHistory
         */
        HOUSE("house",
                new String[]{"house", "house_image", "house_comment",
                        "user_collection", "browsing_history"},
                new String[]{}),

        /**
         * 预约模块
         * 生成：Appointment
         */
        APPOINTMENT("appointment",
                new String[]{"appointment"},
                new String[]{}),

        /**
         * 合同模块
         * 生成：Agreement
         */
        AGREEMENT("agreement",
                new String[]{"agreement"},
                new String[]{}),

        /**
         * 账单模块
         * 生成：RentBill, PaymentRecord
         */
        BILL("bill",
                new String[]{"rent_bill", "payment_record"},
                new String[]{}),

        /**
         * 报修模块
         * 生成：RepairOrder
         */
        REPAIR("repair",
                new String[]{"repair_order"},
                new String[]{}),

        /**
         * 消息模块：保留 sys_ 前缀
         * 生成：SysMessage
         */
        MESSAGE("message",
                new String[]{"sys_message"},
                new String[]{});  // 不去掉前缀，保留 Sys

        private final String moduleName;
        private final String[] tables;
        private final String[] tablePrefixes;

        Module(String moduleName, String[] tables, String[] tablePrefixes) {
            this.moduleName = moduleName;
            this.tables = tables;
            this.tablePrefixes = tablePrefixes;
        }

        public String getModuleName() { return moduleName; }
        public String[] getTables() { return tables; }
        public String[] getTablePrefixes() { return tablePrefixes; }
    }
}
