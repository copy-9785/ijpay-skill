

# IJPay 技能指南

## 概述

IJPay 是一个专业的 Java 支付开发集成库，专为 Spring Boot 项目设计。本项目提供了一份全面的 IJPay 开发指南，涵盖微信支付（V2/V3）、支付宝、银联、京东、PayPal 等主流支付渠道的集成方案。

## 支持的支付渠道

| 支付渠道 | 版本 | 支持功能 |
|---------|------|---------|
| 微信支付 | V2/V3 | 统一下单、支付回调、退款、转账、订单查询 |
| 支付宝 | 全部 | 电脑支付、手机支付、APP 支付、跨境支付 |
| 银联 | - | 快捷支付、网关支付 |
| 京东支付 | - | 支付、退款、查询 |
| PayPal | - | 支付、退款、查询 |

## 快速开始

### 1. 添加 Maven 依赖

```xml
<!-- 微信支付 V2 -->
<dependency>
    <groupId>com.ijpay</groupId>
    <artifactId>ijpay-wxpay</artifactId>
    <version>2.14.0</version>
</dependency>

<!-- 微信支付 V3 -->
<dependency>
    <groupId>com.ijpay</groupId>
    <artifactId>ijpay-wxpay</artifactId>
    <version>3.0.0</version>
</dependency>

<!-- 支付宝 -->
<dependency>
    <groupId>com.ijpay</groupId>
    <artifactId>ijpay-alipay</artifactId>
    <version>2.14.0</version>
</dependency>
```

### 2. 配置参数

在 `application.yml` 中配置支付参数：

```yaml
# 微信支付配置
wxpay:
  app-id: 你的应用ID
  app-secret: 你的应用密钥
  mch-id: 商户号
  partner-key: 商户密钥
  cert-path: 微信支付证书路径
  domain: 回调域名

# 支付宝配置
alipay:
  app-id: 你的应用ID
  private-key: 你的私钥
  public-key: 支付宝公钥
  app-cert-path: 应用证书路径
  ali-pay-cert-path: 支付宝公钥证书路径
  ali-pay-root-cert-path: 支付宝根证书路径
  server-url: 支付宝网关地址
```

### 3. 支付统一下单示例

```java
@Autowired
private WxPayProperties wxPayProperties;

@RequestMapping("/wxPay/scanPay")
@ResponseBody
public String scanPay(HttpServletRequest request) {
    // 构建支付请求参数
    Map<String, String> params = new HashMap<>();
    params.put("appid", wxPayProperties.getAppId());
    params.put("mch_id", wxPayProperties.getMchId());
    params.put("nonce_str", WxPayKit.generateStr());
    params.put("body", "商品描述");
    params.put("out_trade_no", OrderNoUtils.getOrderNo());
    params.put("total_fee", "1");
    params.put("spbill_create_ip", IpUtils.getIp(request));
    params.put("notify_url", wxPayProperties.getDomain() + "/wxPay/payNotify");
    params.put("trade_type", "NATIVE");
    
    // 生成签名并发送请求
    String sign = WxPayKit.createSign(params, wxPayProperties.getPartnerKey());
    params.put("sign", sign);
    String xmlResult = WxPayApi.pushOrder(false, WxPayKit.mapToXml(params));
    
    // 解析返回结果
    Map<String, String> result = WxPayKit.xmlToMap(xmlResult);
    return result.get("code_url");
}
```

## 目录结构

```
ijpay-skill/
├── SKILL.md              # 主入口文档
├── references/
│   ├── alipay.md        # 支付宝开发指南
│   ├── wxpay-v2.md      # 微信支付 V2 开发指南
│   └── wxpay-v3.md      # 微信支付 V3 开发指南
├── templates/           # 配置模板
│   ├── AliPayConfiguration.java
│   ├── AliPayProperties.java
│   ├── PayController.java
│   ├── WxPayConfiguration.java
│   └── WxPayProperties.java
└── LICENSE
```

## 核心功能

- **统一下单**：支持多种支付场景的统一下单接口
- **异步回调**：安全的支付结果通知处理机制
- **退款处理**：支持全额退款和部分退款
- **订单查询**：实时查询支付状态和订单信息
- **证书管理**：自动处理微信支付证书下载和更新
- **签名验证**：完善的请求和响应签名验证机制

## 参考文档

- [支付宝开发指南](./references/alipay.md)
- [微信支付 V2 开发指南](./references/wxpay-v2.md)
- [微信支付 V3 开发指南](./references/wxpay-v3.md)

## 常见问题

### 1. 微信支付回调验签失败

确保使用正确的商户密钥，并按照官方文档要求的签名算法进行签名。建议使用官方提供的 SDK 进行签名验证。

### 2. 支付宝公钥证书更新

当支付宝公钥证书更新时，需要及时更新本地缓存的证书文件，否则会导致验签失败。

### 3. 微信支付 V3 证书序列号

V3 接口要求在请求头中传入证书序列号，可通过以下方式获取：

```java
String serialNo = WxPayCertUtils.getCertSerialNo(wxPayProperties.getCertPath());
```

## 注意事项

1. 所有支付接口调用必须进行异常处理
2. 支付回调必须实现幂等性，避免重复处理
3. 敏感信息（如私钥）请妥善保管，不要提交到代码仓库
4. 生产环境请使用正式的商户资质进行配置
5. 建议在测试环境充分验证后再切换到生产环境

## 许可证

本项目基于 MIT 许可证开源。