package cn.raindrop;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RefurbishedMonitor {

//    @SneakyThrows
//    public static void main(String[] args) {
//        try {
//            // 启动监控
//            startMonitoring();
//        } catch (Exception e) {
//            log.error("初始化失败: {}", e.getMessage(), e);
//        }
//
//        // 从本地文件读取 HTML
////        log.info("当前工作目录: {}", System.getProperty("user.dir"));
//
//
////        try (InputStream is = RefurbishedMonitor.class.getResourceAsStream("/apple_refurbished_exists.html")) {
////            if (is == null) {
////                log.error("错误：找不到资源文件 /apple_refurbished_exists.html");
////                return;
////            }
////            String html = new String(is.readAllBytes(), StandardCharsets.UTF_8);
////            log.info("{}", checkProductAvailabilityV2(html));
////            // 后续处理 html ...
////        } catch (Exception e) {
////            log.error("处理本地文件失败", e);
////        }
//    }

    @Scheduled(fixedRate = 300000)
    public void startMonitoring() {
        try {
            log.info("开始检查苹果官翻机页面...");
            String html = NetworkUtil.get(Config.APPLE_REFURBISHED_URL);
            log.info("获取页面内容成功，开始检查是否有符合条件的产品...");
            CheckResult result = checkProductAvailabilityV2(html);

            if (result.isAvailable()) {
                log.info("发现符合条件的产品！");
                sendNotification(result);
                // 找到后可以选择停止监控或继续
            } else {
                log.info("未发现符合条件的产品，继续监控...");
            }

            log.info("本次检查完成，等待下一次检查...");
        } catch (Exception e) {
            log.info("错误", "监控过程中发生错误: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private boolean checkProductAvailability(String html) {
        // 构建正则表达式，精确匹配M5、32GB、1TB的MacBook Pro
        // 使用更精确的匹配，确保M5是完整的单词，且只匹配MacBook Pro产品
        String pattern = "MacBook Pro.*Apple M5.*32GB.*1TB|MacBook Pro.*32GB.*Apple M5.*1TB|MacBook Pro.*1TB.*Apple M5.*32GB";
        Pattern r = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Matcher m = r.matcher(html);
        return m.find();
    }

    private CheckResult checkProductAvailabilityV2(String html) {
        // 1. 提取 REFURB_GRID_BOOTSTRAP JSON
        String regex = "window\\.REFURB_GRID_BOOTSTRAP\\s*=\\s*(\\{.*?\\});";
        Pattern pattern = Pattern.compile(regex, Pattern.DOTALL);
        Matcher matcher = pattern.matcher(html);
        if (!matcher.find()) {
            log.info("未找到 REFURB_GRID_BOOTSTRAP 数据");
            return CheckResult.builder().available(false).build();
        }
        String jsonStr = matcher.group(1);

        // 2. 解析 JSON
        Gson gson = new Gson();
        JsonObject root = gson.fromJson(jsonStr, JsonObject.class);
        JsonArray tiles = root.getAsJsonArray("tiles");
        if (tiles == null || tiles.size() == 0) {
            log.info("产品列表为空");
            return CheckResult.builder().available(false).build();
        }

        List<String> buyUrlList = new ArrayList<>();
        List<String> productNameList = new ArrayList<>();
        // 3. 遍历初步筛选
        for (int i = 0; i < tiles.size(); i++) {
            JsonObject tile = tiles.get(i).getAsJsonObject();

            // 在初步筛选通过后、请求详情页之前
            String title = getString(tile, "title");
            if (title != null && title.contains("纳米纹理显示屏")) {
                continue;
            }

            JsonObject filters = tile.getAsJsonObject("filters");
            if (filters == null) continue;
            JsonObject dimensions = filters.getAsJsonObject("dimensions");
            if (dimensions == null) continue;

            // 获取价格
            JsonObject priceObj = tile.getAsJsonObject("price");
            if (priceObj == null) continue;
            JsonObject currentPrice = priceObj.getAsJsonObject("currentPrice");
            if (currentPrice == null) continue;
            String rawAmount = getString(currentPrice, "raw_amount"); // 如 "13599.00"
            if (rawAmount == null) continue;
            double price = Double.parseDouble(rawAmount);

            // 筛选条件
            if (title.contains(Config.TARGET_CPU) && price >= Config.TARGET_PRICE_MIN && price <= Config.TARGET_PRICE_MAX) {

                String productUrl = getString(tile, "productDetailsUrl");
                if (productUrl != null && !productUrl.isEmpty()) {
                    log.info("发现初步匹配产品: " + getString(tile, "title") + " , 价格: " + price + " , 详情链接: " + productUrl);
                    // 4. 请求详情页
                    try {
                        String fullProductUrl = Config.APPLE_BASE_URL + productUrl;
                        String detailHtml = NetworkUtil.get(fullProductUrl); // 复用你的 NetworkUtil.get
                        Map<String, String> specs = extractProductSpecs(detailHtml);
                        String memory = specs.getOrDefault("memory", "");
                        String storage = specs.getOrDefault("storage", "");
                        if (Config.TARGET_MEMORY.equals(memory) && Config.TARGET_STORAGE.equals(storage)) {
                            buyUrlList.add(fullProductUrl);
                            productNameList.add(title);
                        } else {
                            log.info("产品不符合内存/容量或包含纳米纹理: memory=" + memory + ", storage=" + storage);
                        }
                    } catch (Exception e) {
                        log.info("请求详情页失败: " + productUrl + ", 错误: " + e.getMessage());
                    }
                }
            }
        }

        if (CollectionUtils.isNotEmpty(buyUrlList))
            return CheckResult.builder().available(true).buyUrlList(buyUrlList).productNameList(productNameList).build();
        return CheckResult.builder().available(false).build();
    }

    // 辅助方法
    private String getString(JsonObject obj, String key) {
        if (obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return null;
    }

    private Map<String, String> extractProductSpecs(String detailHtml) {
        Map<String, String> result = new HashMap<>();

        // 1. 提取内存（例如 "24GB 统一内存"）
        Pattern memPattern = Pattern.compile("(\\d+)\\s*GB\\s*统一内存", Pattern.CASE_INSENSITIVE);
        Matcher memMatcher = memPattern.matcher(detailHtml);
        if (memMatcher.find()) {
            result.put("memory", memMatcher.group(1) + "GB");
        } else {
            // 备选：更宽松的匹配
            memPattern = Pattern.compile("(\\d+)\\s*GB.*内存", Pattern.CASE_INSENSITIVE);
            memMatcher = memPattern.matcher(detailHtml);
            if (memMatcher.find()) {
                result.put("memory", memMatcher.group(1) + "GB");
            }
        }

        // 2. 提取存储容量（支持 GB 和 TB）
        Pattern storagePattern = Pattern.compile("(\\d+)\\s*(GB|TB)\\s*固态硬盘", Pattern.CASE_INSENSITIVE);
        Matcher storageMatcher = storagePattern.matcher(detailHtml);
        if (storageMatcher.find()) {
            String capacity = storageMatcher.group(1);
            String unit = storageMatcher.group(2).toUpperCase();
            result.put("storage", capacity + unit);
            result.put("storageUnit", unit);
        }

        // 3. 提取屏幕尺寸（英寸）
        Pattern sizePattern = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*英寸", Pattern.CASE_INSENSITIVE);
        Matcher sizeMatcher = sizePattern.matcher(detailHtml);
        if (sizeMatcher.find()) {
            result.put("screenSize", sizeMatcher.group(1));
        }

        // 4. 检测纳米纹理显示屏
        boolean hasNanoTexture = detailHtml.contains("纳米纹理");
        result.put("hasNanoTexture", String.valueOf(hasNanoTexture));

        return result;
    }

    private void sendNotification(CheckResult checkResult) {
        try {
            log.info("准备发送邮件通知...");
            String subject = "【提醒】苹果官翻机 " + Config.TARGET_CPU + " " + Config.TARGET_MEMORY + " " + Config.TARGET_STORAGE + " MacBook Pro 已上架";
            String content = "尊敬的用户，\n\n您关注的苹果官翻机 " + Config.TARGET_CPU + " " + Config.TARGET_MEMORY + " " + Config.TARGET_STORAGE + " MacBook Pro 已上架！\n\n请及时查看";
            for (int i = 0; i < checkResult.getBuyUrlList().size(); i++) {
                content += "\n\n产品名称：" + checkResult.getProductNameList().get(i) + "\n购买链接：" + checkResult.getBuyUrlList().get(i);
            }
            EmailUtil.sendEmail(subject, content);
            log.info("邮件发送成功");
        } catch (Exception e) {
            log.error("错误", "发送邮件失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    static class CheckResult {
        private boolean available;
        private List<String> buyUrlList;
        private List<String> productNameList;
    }
}