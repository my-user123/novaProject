package com.yang.code.common.utils;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * 邮件发送工具类
 * <p>
 * 封装 Spring Mail 的发送逻辑，支持：
 * - 普通文本邮件（验证码、通知等）
 * - HTML 富文本邮件（带样式的模板邮件）
 * - 使用前确保 application.yml 中已正确配置 spring.mail 相关项
 * </p>
 * <p>
 * 快速使用示例：
 *
 * <pre>
 * // 发送文本邮件
 * emailUtils.sendText("目标邮箱@qq.com", "邮件主题", "邮件正文内容");
 *
 * // 发送 HTML 邮件（验证码模板）
 * String html = "&lt;h2&gt;您的验证码为：&lt;b&gt;123456&lt;/b&gt;&lt;/h2&gt;&lt;p&gt;5分钟内有效&lt;/p&gt;";
 * emailUtils.sendHtml("目标邮箱@qq.com", "验证码", html);
 * </pre>
 * </p>
 *
 * @author yang
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailUtils {

    private final JavaMailSender mailSender;

    /**
     * 发件人邮箱地址，从配置文件注入
     */
    @Value("${spring.mail.username}")
    private String from;

    /**
     * 发件人显示名称，从自定义配置注入（如"后端模板系统"）
     */
    @Value("${email.from-name}")
    private String fromName;

    // ==================== 普通文本邮件 ====================

    /**
     * 发送普通文本邮件（无样式，适合简单通知）
     *
     * @param to      收件人邮箱
     * @param subject 邮件主题
     * @param content 邮件正文（纯文本）
     */
    public void sendText(String to, String subject, String content) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            // 发件人（Spring Mail 要求与配置的 username 一致，否则部分邮件服务商会拒绝）
            message.setFrom(from);
            // 收件人
            message.setTo(to);
            // 主题
            message.setSubject(subject);
            // 正文
            message.setText(content);
            mailSender.send(message);
            log.info("文本邮件发送成功 -> {}", to);
        } catch (Exception e) {
            log.error("文本邮件发送失败，收件人: {}, 原因: {}", to, e.getMessage(), e);
            throw new RuntimeException("邮件发送失败：" + e.getMessage());
        }
    }

    // ==================== HTML 富文本邮件 ====================

    /**
     * 发送 HTML 格式邮件（支持样式、图片链接等，适合验证码、欢迎邮件等场景）
     *
     * @param to          收件人邮箱
     * @param subject     邮件主题
     * @param htmlContent HTML 格式的邮件正文
     */
    public void sendHtml(String to, String subject, String htmlContent) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            // true 表示支持多部分内容（附件/HTML），第二个参数指定编码
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            // 设置发件人显示名（"后端模板系统 <2394358697@qq.com>" 格式）
            helper.setFrom(from, fromName);
            helper.setTo(to);
            helper.setSubject(subject);
            // true 表示正文内容是 HTML 格式
            helper.setText(htmlContent, true);
            mailSender.send(mimeMessage);
            log.info("HTML 邮件发送成功 -> {}", to);
        } catch (Exception e) {
            log.error("HTML 邮件发送失败，收件人: {}, 原因: {}", to, e.getMessage(), e);
            throw new RuntimeException("邮件发送失败：" + e.getMessage());
        }
    }

    // ==================== 常用业务封装 ====================

    /**
     * 发送验证码邮件（HTML 格式，带简单样式）
     * <p>
     * 使用示例：
     *
     * <pre>
     * emailUtils.sendVerificationCode("user@qq.com", "123456", 5);
     * </pre>
     * </p>
     *
     * @param to      收件人邮箱
     * @param code    验证码
     * @param minutes 有效期（分钟）
     */
    public void sendVerificationCode(String to, String code, int minutes) {
        String subject = "【" + fromName + "】邮箱验证码";
        String html = "<div style='font-family:Arial,sans-serif;max-width:480px;margin:0 auto;padding:24px;border:1px solid #eee;border-radius:8px'>"
                + "<h2 style='color:#333'>邮箱验证码</h2>"
                + "<p style='color:#555'>您好，您正在进行邮箱验证，验证码为：</p>"
                + "<div style='font-size:36px;font-weight:bold;color:#4F46E5;letter-spacing:8px;margin:16px 0'>" + code
                + "</div>"
                + "<p style='color:#888;font-size:13px'>验证码有效期 <b>" + minutes + " 分钟</b>，请勿泄露给他人。</p>"
                + "<p style='color:#aaa;font-size:12px;margin-top:24px'>如非本人操作，请忽略此邮件。</p>"
                + "</div>";
        sendHtml(to, subject, html);
    }
}
