---
name: ijpay-skill
description: IJPay 支付开发指南。当需要在 Spring Boot 项目中集成微信支付(V2/V3)、支付宝、银联、京东、PayPal 支付，或涉及支付下单、异步回调、退款、转账、订单查询等支付功能开发时使用此 skill。
---

# IJPay 支付集成指南（主入口）

IJPay 是开箱即用的 Java 支付工具库（不依赖任何 MVC 框架）。本 skill 基于 IJPay 2.9.12 + Spring Boot 2.x + JDK 8 官方 Demo 整理。

## 按需加载参考文档（渐进披露）

**不要一次性读取所有文件**，按当前任务只读对应文档：

| 任务场景 | 读取 |
|---|---|
| 微信支付 V2（公众号/小程序/扫码/H5/APP/退款/转账） | [references/wxpay-v2.md](references/wxpay-v2.md) |
| 微信支付 V3（JSON 接口/平台证书/公钥模式） | [references/wxpay-v3.md](references/wxpay-v3.md) |
| 支付宝（电脑/手机网站/App/当面付/退款/转账） | [references/alipay.md](references/alipay.md) |

代码骨架直接复用模板（按需复制到目标项目后修改包名）：
`templates/WxPayProperties.java`、`templates/WxPayConfiguration.java`、`templates/AliPayProperties.java`、`templates/AliPayConfiguration.java`、`templates/PayController.java`

## 接入步骤总览

1. pom.xml 按需引入渠道模块（见下）
2. 复制 `templates/` 中对应的 Properties + Configuration 到项目，改包名
3. 在 `application.yml` 中追加对应渠道的配置（**密钥不入库、不提交 git**；yml 方式无需 `@PropertySource`）
4. 按 `references/` 对应文档实现业务 Controller（回调、退款、查询等）

## 引入依赖

groupId 均为 `com.github.javen205`，**按需引入**：

```xml
<properties>
    <ijpay.version>2.9.12</ijpay.version>
</properties>

<!-- 微信支付 -->
<dependency>
    <groupId>com.github.javen205</groupId>
    <artifactId>IJPay-WxPay</artifactId>
    <version>${ijpay.version}</version>
</dependency>
<!-- 支付宝 -->
<dependency>
    <groupId>com.github.javen205</groupId>
    <artifactId>IJPay-AliPay</artifactId>
    <version>${ijpay.version}</version>
</dependency>
<!-- 银联：会带入较多依赖，可能导致 Maven 打包异常，确有需要再引入 -->
<dependency>
    <groupId>com.github.javen205</groupId>
    <artifactId>IJPay-UnionPay</artifactId>
    <version>${ijpay.version}</version>
</dependency>
```

另有 `IJPay-QQ`、`IJPay-JDPay`、`IJPay-PayPal` 可选。

## 核心类速查

| 类 | 作用 |
|---|---|
| `WxPayApi` / `AliPayApi` | 支付 API 静态入口（下单、查询、退款、转账等） |
| `WxPayApiConfig` / `AliPayApiConfig` | 商户配置（builder 构建，build 时自动注册进 Kit） |
| `WxPayApiConfigKit` / `AliPayApiConfigKit` | 配置容器（多 appId + ThreadLocal 隔离） |
| `WxPayKit` / `PayKit` | 工具类（签名、验签、XML/Map 转换、证书） |
| `HttpKit` | 读取回调报文：`HttpKit.readData(request)` |
| `UnifiedOrderModel` 等 | 各接口请求参数模型（builder + createSign） |

## 通用红线（跨渠道必读）

1. **金额单位**：微信 V2 是**分**（整数）；微信 V3 是**分**（整数）；支付宝是**元**（两位小数字符串）。
2. **签名一致性**：微信 V2 统一下单的签名类型（MD5/HMACSHA256）必须与回调验签一致；支付宝统一 RSA2。
3. **回调幂等**：微信/支付宝都会重复发送通知，处理前必须先查订单状态，成功处理后再返回成功应答。
4. **回调地址**：`notify_url` 必须外网可访问（配置 `domain`），本地调试用内网穿透。
5. **证书**：微信 V2 退款/企业付款/红包必须传 `certPath`(p12) 和 `mchId`；支付宝证书模式三个证书路径缺一不可，用 `buildByCert()`。
6. **回调读报文**：微信 V2 回调是 XML、V3 是 JSON 密文，一律用 `HttpKit.readData(request)` 读取，不要用 `request.getParameterMap`。
7. **验签失败排查**：确认用的是支付宝**公钥**（不是应用公钥）、微信 `partnerKey`（API 密钥而非 AppSecret）。

## 参考实现

完整可运行示例见 IJPay-Demo-SpringBoot 仓库：
- 微信 V2：`controller/wxpay/WxPayController.java`
- 微信 V3：`controller/wxpay/WxPayV3Controller.java`
- 支付宝：`controller/alipay/AliPayController.java`
- 配置类：`entity/WxPayBean.java`、`entity/AliPayBean.java`、`entity/WxPayV3Bean.java`
- 拦截器（多商户模式）：`interceptor/WxPayInterceptor.java`、`interceptor/AliPayInterceptor.java`

官方文档：https://javen205.gitee.io/ijpay
