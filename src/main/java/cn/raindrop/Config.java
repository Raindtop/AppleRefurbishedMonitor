package cn.raindrop;

import java.util.ArrayList;

public class Config {
    // 苹果官翻机API地址
    public static final String APPLE_BASE_URL = "https://www.apple.com.cn";
    
    // 监控的产品配置
    public static final String TARGET_PUSH_YEAR = "2025";   // 产品推出年份 比如M5的MacBook 是2025年推出的就设置为2025
    public static final String TARGET_CPU = "M5";           // CPU 型号 M5是会查询M5 系列家族信息
    public static final String TARGET_MEMORY = "16GB";      // 内存大小
    public static final String TARGET_STORAGE = "1TB";      // 存储大小
    // 价格设置 预期价格
    public static final Double TARGET_PRICE_MAX = 14599.0;
    public static final Double TARGET_PRICE_MIN = 10599.0;

    // MacBook Pro 抓包地址
    public static final String APPLE_REFURBISHED_URL = APPLE_BASE_URL + "/shop/refurbished/mac/" + TARGET_PUSH_YEAR + "-macbook-pro";
    
    // 邮件配置
    public static final String SMTP_HOST = "smtp.qq.com";
    public static final int SMTP_PORT = 465;
    public static final String SMTP_USERNAME = "fromMail@qq.com";
    public static final String SMTP_PASSWORD = "password";

    // 发送邮件地址
    public static final ArrayList<String> RECIPIENT_EMAIL_LIST = new ArrayList<String>(){{
        add("123@gmail.com");
    }};
}