package com.example.pay.config;

import com.ijpay.wxpay.WxPayApiConfig;
import com.ijpay.wxpay.WxPayApiConfigKit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.PostConstruct;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 微信支付 V2 配置类（模板，单商户模式）
 *
 * 启动时构建 WxPayApiConfig（build() 会自动注册进 WxPayApiConfigKit），
 * 并通过拦截器在 /wxPay/** 每次请求前设置 ThreadLocal，
 * Controller 中即可直接调用 WxPayApiConfigKit.getWxPayApiConfig()。
 *
 * 多商户（多个 appId）场景参考 IJPay-Demo 的
 * AbstractWxPayApiController + WxPayInterceptor 模式（见 skill 文档）。
 */
@Configuration
public class WxPayConfiguration implements WebMvcConfigurer {

    @Autowired
    private WxPayProperties wxPayProperties;

    private WxPayApiConfig wxPayApiConfig;

    @PostConstruct
    public void initWxPayConfig() {
        wxPayApiConfig = WxPayApiConfig.builder()
            .appId(wxPayProperties.getAppId())
            .mchId(wxPayProperties.getMchId())
            .partnerKey(wxPayProperties.getPartnerKey())
            .certPath(wxPayProperties.getCertPath())
            .domain(wxPayProperties.getDomain())
            .build();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                WxPayApiConfigKit.setThreadLocalWxPayApiConfig(wxPayApiConfig);
                return true;
            }
        }).addPathPatterns("/wxPay/**");
    }
}
