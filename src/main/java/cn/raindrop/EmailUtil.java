package cn.raindrop;

import cn.hutool.extra.mail.MailAccount;
import cn.hutool.extra.mail.MailUtil;

public class EmailUtil {
    public static void sendEmail(String subject, String content) {
        // 构建邮件账户
        MailAccount account = new MailAccount();
        account.setHost(Config.SMTP_HOST);
        account.setPort(Config.SMTP_PORT);
        account.setAuth(true);
        account.setFrom(Config.SMTP_USERNAME);
        account.setUser(Config.SMTP_USERNAME);
        account.setPass(Config.SMTP_PASSWORD);
        account.setStarttlsEnable(true);
        
        // 发送邮件
        for (String sendEmail : Config.RECIPIENT_EMAIL_LIST) {
            MailUtil.send(account, sendEmail, subject, content, false);
        }
        System.out.println("邮件发送成功");
    }
}