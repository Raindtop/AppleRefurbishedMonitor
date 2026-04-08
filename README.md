# AppleRefurbishedMonitor

苹果官翻机监控工具，基于 Spring Boot 定时任务，自动监控苹果中国官网翻新机页面，发现符合条件的产品后通过邮件发送通知。

## 功能特性

- **定时监控**：每隔 5 分钟自动抓取苹果官翻机页面，无需人工干预
- **精准筛选**：根据 CPU 型号、内存大小、存储容量、价格区间多维度过滤产品
- **详情验证**：初步筛选通过后，自动访问产品详情页进一步验证规格，避免误报
- **排除特殊型号**：自动跳过含纳米纹理显示屏的产品
- **邮件通知**：发现目标产品后，立即发送邮件通知，包含产品名称和购买链接
- **进程管理**：提供 Shell 脚本，支持一键启动、停止、重启和状态查询

## 技术栈

| 依赖 | 版本 | 用途 |
|------|------|------|
| Spring Boot | 2.6.3 | 核心框架、定时任务 |
| OkHttp3 | 4.12.0 | HTTP 页面请求 |
| Gson | 2.11.0 | 解析页面内嵌 JSON 数据 |
| Jsoup | 1.18.1 | HTML 解析 |
| Hutool | 5.8.25 | 邮件发送工具 |
| Lombok | 1.18.34 | 简化 POJO 代码 |
| Commons Collections4 | 4.4 | 集合工具类 |

## 项目结构

```
AppleRefurbishedMonitor/
├── src/main/java/cn/raindrop/
│   ├── MacMonitorApplication.java   # Spring Boot 启动类
│   ├── RefurbishedMonitor.java      # 核心监控逻辑（定时任务）
│   ├── Config.java                  # 监控目标配置（CPU/内存/价格等）
│   ├── NetworkUtil.java             # HTTP 请求工具
│   └── EmailUtil.java               # 邮件发送工具
├── src/main/resources/
│   ├── application.yml              # Spring Boot 配置
│   └── logback-spring.xml           # 日志配置
├── monitor.sh                       # 进程管理脚本
└── pom.xml
```

## 配置说明

所有监控目标参数集中在 `Config.java` 中：

```java
// 监控目标配置
public static final String TARGET_PUSH_YEAR = "2025";   // 产品推出年份
public static final String TARGET_CPU       = "M5";     // CPU 型号
public static final String TARGET_MEMORY    = "32GB";   // 目标内存
public static final String TARGET_STORAGE   = "1TB";    // 目标存储

// 价格区间（单位：元）
public static final Double TARGET_PRICE_MAX = 14599.0;
public static final Double TARGET_PRICE_MIN = 13599.0;

// 邮件配置
public static final String SMTP_HOST     = "smtp.qq.com";
public static final int    SMTP_PORT     = 465;
public static final String SMTP_USERNAME = "your_email@qq.com";   // 发件人
public static final String SMTP_PASSWORD = "your_smtp_password";  // SMTP 授权码

// 收件人列表（支持多个）
public static final ArrayList<String> RECIPIENT_EMAIL_LIST = new ArrayList<>() {{
    add("recipient@163.com");
}};
```

> **注意**：`SMTP_PASSWORD` 填写的是 QQ 邮箱的 **SMTP 授权码**，不是邮箱登录密码。可在 QQ 邮箱 → 设置 → 账户 → 生成授权码处获取。

## 快速开始

### 1. 修改配置

编辑 `Config.java`，填入你的目标产品参数和邮件配置。

### 2. 打包

```bash
mvn clean package -DskipTests
```

打包成功后，在 `target/` 目录下生成 `AppleRefurbishedMonitor.jar`。

### 3. 使用 Shell 脚本管理进程

将 `monitor.sh` 和打包好的 JAR 文件放在同一目录下，赋予脚本执行权限：

```bash
chmod +x monitor.sh
```

**启动监控**：
```bash
./monitor.sh start
```

**查看状态**：
```bash
./monitor.sh status
```

**停止监控**：
```bash
./monitor.sh stop
```

**重启**：
```bash
./monitor.sh restart
```

启动后，程序会在当前目录生成以日期命名的日志文件，例如：`apple_refurbished_monitor_2026-04-08.log`。

### 4. 直接运行（调试用）

```bash
java -jar target/AppleRefurbishedMonitor.jar
```

## 监控原理

1. 每 5 分钟请求苹果官翻机页面：`https://www.apple.com.cn/shop/refurbished/mac/{年份}-macbook-pro`
2. 从页面 HTML 中提取 `window.REFURB_GRID_BOOTSTRAP` 内嵌 JSON 数据
3. 遍历产品列表，按 **CPU 型号 + 价格区间** 进行初步筛选，同时跳过纳米纹理显示屏型号
4. 对初步筛选通过的产品，访问其详情页，通过正则提取 **内存** 和 **存储容量** 进行二次验证
5. 完全匹配后，通过邮件发送产品名称和购买链接通知用户

## 日志

日志文件默认输出路径为项目根目录的 `logs/` 文件夹，分为 `debug.log` 和 `error.log`，按日期滚动归档。

## 效果展示

当监控到符合条件的苹果官翻机上架时，收到的邮件通知效果如下：

![邮件通知效果示例](imgs/example.jpg)
