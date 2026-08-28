package com.example.pay.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 支付宝配置（模板）
 *
 * 使用前：
 * 1. 修改包名为目标项目包名
 * 2. 在 application.yml 中追加 alipay.* 配置（Spring Boot 自动绑定，无需 @PropertySource）
 * 3. 注意 publicKey 是「支付宝公钥」不是应用公钥；证书模式三个路径缺一不可
 * 4. 密钥不要提交到 git
 */
@Component
@ConfigurationProperties(prefix = "alipay")
public class AliPayProperties {

    /** 应用 appId */
    private String appId;
    /** 应用私钥 */
    private String privateKey;
    /** 支付宝公钥（普通公钥模式；由应用公钥上传开放平台换取） */
    private String publicKey;
    /** 应用公钥证书路径（证书模式） */
    private String appCertPath;
    /** 支付宝公钥证书路径（证书模式） */
    private String aliPayCertPath;
    /** 支付宝根证书路径（证书模式） */
    private String aliPayRootCertPath;
    /** 支付网关：正式 https://openapi.alipay.com/gateway.do，沙箱 https://openapi.alipaydev.com/gateway.do */
    private String serverUrl;
    /** 外网可访问域名（拼接回调地址用） */
    private String domain;

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getPrivateKey() {
        return privateKey;
    }

    public void setPrivateKey(String privateKey) {
        this.privateKey = privateKey;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public void setPublicKey(String publicKey) {
        this.publicKey = publicKey;
    }

    public String getAppCertPath() {
        return appCertPath;
    }

    public void setAppCertPath(String appCertPath) {
        this.appCertPath = appCertPath;
    }

    public String getAliPayCertPath() {
        return aliPayCertPath;
    }

    public void setAliPayCertPath(String aliPayCertPath) {
        this.aliPayCertPath = aliPayCertPath;
    }

    public String getAliPayRootCertPath() {
        return aliPayRootCertPath;
    }

    public void setAliPayRootCertPath(String aliPayRootCertPath) {
        this.aliPayRootCertPath = aliPayRootCertPath;
    }

    public String getServerUrl() {
        return serverUrl;
    }

    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }
}
