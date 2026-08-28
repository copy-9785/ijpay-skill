package com.example.pay.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信支付 V2 配置（模板）
 *
 * 使用前：
 * 1. 修改包名为目标项目包名
 * 2. 在 application.yml 中追加 wxpay.* 配置（Spring Boot 自动绑定，无需 @PropertySource）
 * 3. 密钥不要提交到 git
 */
@Component
@ConfigurationProperties(prefix = "wxpay")
public class WxPayProperties {

    /** 应用 AppId */
    private String appId;
    /** 应用 AppSecret（网页授权获取 openid 时使用，纯支付可不填） */
    private String appSecret;
    /** 微信支付商户号 */
    private String mchId;
    /** API 密钥（V2 签名/验签用，不是 AppSecret） */
    private String partnerKey;
    /** apiclient_cert.p12 证书路径（退款/企业付款/红包必用） */
    private String certPath;
    /** 外网可访问域名，如 https://xxx.com（拼接回调地址用） */
    private String domain;

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppSecret() {
        return appSecret;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getMchId() {
        return mchId;
    }

    public void setMchId(String mchId) {
        this.mchId = mchId;
    }

    public String getPartnerKey() {
        return partnerKey;
    }

    public void setPartnerKey(String partnerKey) {
        this.partnerKey = partnerKey;
    }

    public String getCertPath() {
        return certPath;
    }

    public void setCertPath(String certPath) {
        this.certPath = certPath;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }
}
