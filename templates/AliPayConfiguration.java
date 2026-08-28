package com.example.pay.config;

import com.ijpay.alipay.AliPayApiConfig;
import com.ijpay.alipay.AliPayApiConfigKit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.PostConstruct;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 支付宝配置类（模板，单商户模式，证书模式）
 *
 * 启动时构建 AliPayApiConfig（buildByCert() 会自动注册进 AliPayApiConfigKit），
 * 并通过拦截器在 /aliPay/** 每次请求前设置 ThreadLocal，
 * Controller 中即可直接调用 AliPayApiConfigKit.getAliPayApiConfig()。
 *
 * 普通公钥模式：去掉三个 setCertPath，结尾改为 .build()。
 * 多商户场景参考 IJPay-Demo 的 AbstractAliPayApiController + AliPayInterceptor 模式。
 */
@Configuration
public class AliPayConfiguration implements WebMvcConfigurer {

    @Autowired
    private AliPayProperties aliPayProperties;

    private AliPayApiConfig aliPayApiConfig;

    @PostConstruct
    public void initAliPayConfig() throws Exception {
        aliPayApiConfig = AliPayApiConfig.builder()
            .setAppId(aliPayProperties.getAppId())
            .setAliPayPublicKey(aliPayProperties.getPublicKey())
            .setPrivateKey(aliPayProperties.getPrivateKey())
            .setCharset("UTF-8")
            .setSignType("RSA2")
            .setServiceUrl(aliPayProperties.getServerUrl())
            // 证书模式（推荐）：三个证书路径缺一不可
            .setAppCertPath(aliPayProperties.getAppCertPath())
            .setAliPayCertPath(aliPayProperties.getAliPayCertPath())
            .setAliPayRootCertPath(aliPayProperties.getAliPayRootCertPath())
            .buildByCert();
            // 普通公钥模式：删除上面 4 行，改为 .build()
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                AliPayApiConfigKit.setThreadLocalAliPayApiConfig(aliPayApiConfig);
                return true;
            }
        }).addPathPatterns("/aliPay/**");
    }
}
