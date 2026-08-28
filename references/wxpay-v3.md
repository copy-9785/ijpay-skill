# 微信支付 V3 API 参考

V3 为 JSON 接口体系（RSA 证书/微信支付公钥签名 + AES-GCM 回调解密）。**新商户建议直连 V3**。

## 1. 配置

在 `application.yml` 中追加（prefix = `wxpay-v3`；**不要用 Demo 原来的 `v3`**，顶层的 `v3:` 键太通用，yml 中极易与其他配置冲突）：

```yaml
wxpay-v3:
  appId: 应用编号
  mchId: 微信支付商户号
  keyPath: apiclient_key.pem # 商户API私钥路径
  certPath: apiclient_cert.pem # 商户API证书路径
  certP12Path: apiclient_cert.p12 # 证书路径
  platformCertPath: wx_cert.pem # 平台证书/微信支付公钥文件路径（验签用）
  apiKey3: APIv3密钥 # 回调解密用
  apiKey: APIv2密钥 # 兼容V2接口时用
  publicKeyId: PUB_KEY_ID_xxx # 微信支付公钥ID（公钥模式必填）
  domain: https://xxx.com # 外网域名
```

配置 Bean：`@Component` + `@ConfigurationProperties(prefix = "wxpay-v3")`，字段与 V2 的 Bean 同构（多 `keyPath`/`certPath`/`certP12Path`/`platformCertPath`/`apiKey`/`apiKey3`/`publicKeyId`，少 `appSecret`/`partnerKey`），参考 `templates/WxPayProperties.java` 改造。

## 2. 证书序列号（请求头必传）

```java
// 商户证书序列号（缓存使用，勿每次请求都解析）
X509Certificate certificate = PayKit.getCertificate(wxPayV3Bean.getCertPath());
String serialNo = certificate.getSerialNumber().toString(16).toUpperCase();
// 可顺带检查有效期（提前 -2 天预警）
boolean isValid = PayKit.checkCertificateIsValid(certificate, wxPayV3Bean.getMchId(), -2);

// 平台证书序列号
X509Certificate platCert = PayKit.getCertificate(FileUtil.getInputStream(wxPayV3Bean.getPlatformCertPath()));
String platSerialNo = platCert.getSerialNumber().toString(16).toUpperCase();
```

## 3. 调用方式：WxPayApi.v3()（注意是 9 个参数）

```java
import com.ijpay.core.IJPayHttpResponse;
import com.ijpay.core.enums.AuthTypeEnum;
import com.ijpay.core.enums.RequestMethodEnum;
import com.ijpay.wxpay.enums.WxDomainEnum;
import com.ijpay.wxpay.enums.v3.BasePayApiEnum;
import com.ijpay.wxpay.model.v3.UnifiedOrderModel;  // 注意：v3 包下的同名模型，链式 setter

UnifiedOrderModel model = new UnifiedOrderModel()
    .setAppid(wxPayV3Bean.getAppId())
    .setMchid(wxPayV3Bean.getMchId())
    .setDescription("商品描述")
    .setOut_trade_no("商户订单号")
    .setNotify_url(wxPayV3Bean.getDomain().concat("/v3/payNotify"))
    .setAmount(new Amount().setTotal(1));   // 单位：分（整数）

IJPayHttpResponse response = WxPayApi.v3(
    RequestMethodEnum.POST,                              // 1 HTTP 方法
    WxDomainEnum.CHINA.toString(),                       // 2 域名枚举（国内）
    BasePayApiEnum.NATIVE_PAY.toString(),                // 3 接口枚举（自动拼 URL）
    wxPayV3Bean.getMchId(),                              // 4 商户号
    getSerialNumber(),                                   // 5 商户证书序列号
    null,                                                // 6 平台证书序列号（请求无需验签时可 null）
    wxPayV3Bean.getKeyPath(),                            // 7 商户API私钥路径
    JSONUtil.toJsonStr(model),                           // 8 JSON 请求体（GET 传 ""）
    AuthTypeEnum.RSA.getCode()                           // 9 认证方式
);

// 响应验签（平台证书模式）
boolean ok = WxPayKit.verifySignature(response, wxPayV3Bean.getPlatformCertPath());
// 微信支付公钥模式（新商户公钥模式用这个）
boolean ok2 = WxPayKit.verifyPublicKeySignature(response, wxPayV3Bean.getPlatformCertPath());

if (response.getStatus() == 200 && ok) {
    JSONObject body = JSONUtil.parseObj(response.getBody());
    String prepayId = body.getStr("prepay_id");
}
```

### 常用接口枚举（`com.ijpay.wxpay.enums.v3`）

| 枚举 | 接口 |
|---|---|
| `BasePayApiEnum.NATIVE_PAY` | Native 下单 |
| `BasePayApiEnum.APP_PAY` | App 下单 |
| `BasePayApiEnum.JS_API_PAY` | JSAPI/小程序下单 |
| `BasePayApiEnum.H5_PAY` | H5 下单 |
| `BasePayApiEnum.ORDER_QUERY_BY_OUT_TRADE_NO` | 商户单号查询（`String.format(..., outTradeNo)`） |
| `TransferApiEnum.TRANSFER_BATCHES` | 商家转账 |
| `ComplaintsApiEnum.*` | 投诉相关 |

另有 `CertAlgorithmTypeEnum`（证书算法）、`RequestMethodEnum.GET/POST/PUT/DELETE`、`WxDomainEnum.CHINA`（国内）等。

### App 支付唤起参数（二次签名）

```java
// V3 的 App 唤起签名（注意与 V2 的 appPrepayIdCreateSign 不同）
Map<String, String> map = WxPayKit.appCreateSign(appId, mchId, prepayId, keyPath);
```

## 4. 支付/退款异步回调（JSON 密文 + 验签解密）

微信 V3 回调通过 **HTTP 头** 传验签参数，报文为密文，验签通过后自动解密：

```java
@RequestMapping("/payNotify")
@ResponseBody
public void payNotify(HttpServletRequest request, HttpServletResponse response) throws IOException {
    String timestamp = request.getHeader("Wechatpay-Timestamp");
    String nonce = request.getHeader("Wechatpay-Nonce");
    String serialNo = request.getHeader("Wechatpay-Serial");
    String signature = request.getHeader("Wechatpay-Signature");

    String result = HttpKit.readData(request);   // 密文报文
    String plainText = null;

    // 方式一：平台证书验签解密（通过证书序列号查找对应证书）
    // plainText = WxPayKit.verifyNotify(serialNo, result, signature, nonce, timestamp,
    //     wxPayV3Bean.getApiKey3(), wxPayV3Bean.getPlatformCertPath());

    // 方式二：微信支付公钥验签解密（serialNo 为公钥ID时）
    if (StringUtils.equals(serialNo, wxPayV3Bean.getPublicKeyId())) {
        plainText = WxPayKit.verifyPublicKeyNotify(result, signature, nonce, timestamp,
            wxPayV3Bean.getApiKey3(), wxPayV3Bean.getPlatformCertPath());
    }

    Map<String, String> map = new HashMap<>(4);
    if (StrUtil.isNotEmpty(plainText)) {
        // TODO 幂等更新订单（解析 plainText JSON：out_trade_no、trade_state 等）
        response.setStatus(200);
        map.put("code", "SUCCESS");
        map.put("message", "SUCCESS");
    } else {
        response.setStatus(500);
        map.put("code", "ERROR");
        map.put("message", "签名错误");
    }
    response.setHeader("Content-type", "application/json");
    response.getOutputStream().write(JSONUtil.toJsonStr(map).getBytes(StandardCharsets.UTF_8));
    response.flushBuffer();
}
```

退款回调 `/refundNotify` 结构完全相同。

## 5. V3 踩坑

1. **区分 V2/V3 的 `UnifiedOrderModel`**：V3 在 `com.ijpay.wxpay.model.v3` 包下，链式 setter（`setOut_trade_no`），金额是 `Amount().setTotal(分)`；V2 是 builder + `createSign`。
2. `WxPayApi.v3()` 是 9 参方法，漏传第 6 参（平台证书序列号）会调到错误重载。
3. 金额单位仍是**分**（整数），与 V2 一致。
4. 回调应答是 **JSON + HTTP 状态码**（200/4xx/5xx），与 V2 的 XML 应答完全不同。
5. `apiKey3` 用于回调解密；`apiKey` 是 V2 密钥，勿混用。
6. 商户证书序列号应缓存（Demo 中存成员变量），避免每次请求解析证书。
7. 平台证书会轮换，需定期调 `CertAlgorithmTypeEnum` 对应的下载接口刷新。
