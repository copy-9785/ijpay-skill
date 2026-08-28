# IJPay Developer Guide

## Overview

IJPay is a professional Java payment development and integration library, designed specifically for Spring Boot projects. This project provides a comprehensive IJPay development guide, covering integration solutions for mainstream payment channels such as WeChat Pay (V2/V3), Alipay, UnionPay, JD Pay, PayPal, etc.

## Supported Payment Channels

| Payment Channel | Version | Supported Features |
|---------|------|---------|
| WeChat Pay | V2/V3 | Unified Order, Payment Callback, Refund, Transfer, Order Query |
| Alipay | All | PC Payment, Mobile Payment, APP Payment, Cross-border Payment |
| UnionPay | - | Quick Payment, Gateway Payment |
| JD Pay | - | Payment, Refund, Query |
| PayPal | - | Payment, Refund, Query |

## Quick Start

### 1. Add Maven Dependencies

```xml
<!-- WeChat Pay V2 -->
<dependency>
    <groupId>com.ijpay</groupId>
    <artifactId>ijpay-wxpay</artifactId>
    <version>2.14.0</version>
</dependency>

<!-- WeChat Pay V3 -->
<dependency>
    <groupId>com.ijpay</groupId>
    <artifactId>ijpay-wxpay</artifactId>
    <version>3.0.0</version>
</dependency>

<!-- Alipay -->
<dependency>
    <groupId>com.ijpay</groupId>
    <artifactId>ijpay-alipay</artifactId>
    <version>2.14.0</version>
</dependency>
```

### 2. Configure Parameters

Configure payment parameters in `application.yml`:

```yaml
# WeChat Pay Configuration
wxpay:
  app-id: Your App ID
  app-secret: Your App Secret
  mch-id: Merchant ID
  partner-key: Merchant Key
  cert-path: WeChat Pay Certificate Path
  domain: Callback Domain

# Alipay Configuration
alipay:
  app-id: Your App ID
  private-key: Your Private Key
  public-key: Alipay Public Key
  app-cert-path: Application Certificate Path
  ali-pay-cert-path: Alipay Public Key Certificate Path
  ali-pay-root-cert-path: Alipay Root Certificate Path
  server-url: Alipay Gateway Address
```

### 3. Unified Order Example

```java
@Autowired
private WxPayProperties wxPayProperties;

@RequestMapping("/wxPay/scanPay")
@ResponseBody
public String scanPay(HttpServletRequest request) {
    // Build payment request parameters
    Map<String, String> params = new HashMap<>();
    params.put("appid", wxPayProperties.getAppId());
    params.put("mch_id", wxPayProperties.getMchId());
    params.put("nonce_str", WxPayKit.generateStr());
    params.put("body", "Product Description");
    params.put("out_trade_no", OrderNoUtils.getOrderNo());
    params.put("total_fee", "1");
    params.put("spbill_create_ip", IpUtils.getIp(request));
    params.put("notify_url", wxPayProperties.getDomain() + "/wxPay/payNotify");
    params.put("trade_type", "NATIVE");
    
    // Generate signature and send request
    String sign = WxPayKit.createSign(params, wxPayProperties.getPartnerKey());
    params.put("sign", sign);
    String xmlResult = WxPayApi.pushOrder(false, WxPayKit.mapToXml(params));
    
    // Parse return result
    Map<String, String> result = WxPayKit.xmlToMap(xmlResult);
    return result.get("code_url");
}
```

## Directory Structure

```
ijpay-skill/
├── SKILL.md              # Main Entry Document
├── references/
│   ├── alipay.md        # Alipay Development Guide
│   ├── wxpay-v2.md      # WeChat Pay V2 Development Guide
│   └── wxpay-v3.md      # WeChat Pay V3 Development Guide
├── templates/           # Configuration Templates
│   ├── AliPayConfiguration.java
│   ├── AliPayProperties.java
│   ├── PayController.java
│   ├── WxPayConfiguration.java
│   └── WxPayProperties.java
└── LICENSE
```

## Core Features

- **Unified Order**: Supports unified order interfaces for multiple payment scenarios
- **Asynchronous Callback**: Secure payment result notification processing mechanism
- **Refund Processing**: Supports full refund and partial refund
- **Order Query**: Real-time query of payment status and order information
- **Certificate Management**: Automatically handles WeChat Pay certificate download and update
- **Signature Verification**: Complete request and response signature verification mechanism

## Reference Documents

- [Alipay Development Guide](./references/alipay.md)
- [WeChat Pay V2 Development Guide](./references/wxpay-v2.md)
- [WeChat Pay V3 Development Guide](./references/wxpay-v3.md)

## Frequently Asked Questions

### 1. WeChat Pay Callback Signature Failure

Ensure the correct merchant key is used, and perform signing according to the signature algorithm required by the official documentation. It is recommended to use the SDK provided by the official party for signature verification.

### 2. Alipay Public Key Certificate Update

When the Alipay public key certificate is updated, the locally cached certificate files need to be updated in a timely manner, otherwise it will lead to signature verification failure.

### 3. WeChat Pay V3 Certificate Serial Number

V3 interfaces require passing the certificate serial number in the request header, which can be obtained via the following method:

```java
String serialNo = WxPayCertUtils.getCertSerialNo(wxPayProperties.getCertPath());
```

## Important Notes

1. All payment interface calls must include exception handling
2. Payment callbacks must implement idempotency to avoid duplicate processing
3. Sensitive information (such as private keys) should be kept safely and not submitted to code repositories
4. Please use formal merchant qualifications for configuration in the production environment
5. It is recommended to fully verify in the test environment before switching to the production environment

## License

This project is open source under the MIT License.