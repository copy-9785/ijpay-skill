# 微信支付 V2 API 参考

IJPay V2 封装的是微信支付 XML 接口（统一下单体系）。适用于存量 V2 商户；新商户建议直连 V3。

## 1. 配置

在 `application.yml` 中追加（yml 方式无需 `@PropertySource`，Spring Boot 自动按 prefix 绑定）：

```yaml
wxpay:
  appId: 应用AppId
  appSecret: 应用AppSecret
  mchId: 微信支付商户号
  partnerKey: API密钥
  certPath: apiclient_cert.p12 # 证书路径（退款/转账/红包必用）
  domain: https://xxx.com # 外网可访问域名
```

> - yml 值含 `#`、`:` 等特殊字符时需加引号（如 `"备注#1"`）；密钥串（base64，含 `+/=`）建议统一用引号包裹。
> - yml 注释用 `#`，写在值后面时与值之间要留空格。
> - 中文乱码问题仅存在于 properties 方案；yml 默认 UTF-8 无此问题。

配置 Bean 见 `templates/WxPayProperties.java`（`@ConfigurationProperties(prefix = "wxpay")`，注意已去掉 `@PropertySource`）。

## 2. 构建配置与多商户隔离

### 单商户（推荐，简单）

启动时构建一次 `WxPayApiConfig`（builder 的 `build()` 会自动注册进 `WxPayApiConfigKit`），配合拦截器设置 ThreadLocal，见 `templates/WxPayConfiguration.java`。Controller 中直接：

```java
WxPayApiConfig config = WxPayApiConfigKit.getWxPayApiConfig();
```

### 多商户（Demo 原版模式）

控制器继承抽象类，拦截器在每次请求前将对应商户配置放入 ThreadLocal：

```java
public abstract class AbstractWxPayApiController {
    public abstract WxPayApiConfig getApiConfig();
}

public class WxPayInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) {
        if (handler instanceof HandlerMethod) {
            Object controller = ((HandlerMethod) handler).getBean();
            if (!(controller instanceof AbstractWxPayApiController)) {
                throw new RuntimeException("控制器需要继承 AbstractWxPayApiController");
            }
            WxPayApiConfigKit.setThreadLocalWxPayApiConfig(
                ((AbstractWxPayApiController) controller).getApiConfig());
            return true;
        }
        return false;
    }
}
// 注册：registry.addInterceptor(new WxPayInterceptor()).addPathPatterns("/wxPay/**");
```

`getApiConfig()` 内部先查 Kit 缓存、 miss 则构建：

```java
WxPayApiConfig apiConfig;
try {
    apiConfig = WxPayApiConfigKit.getApiConfig(wxPayBean.getAppId());
} catch (Exception e) {
    apiConfig = WxPayApiConfig.builder()
        .appId(wxPayBean.getAppId())
        .mchId(wxPayBean.getMchId())
        .partnerKey(wxPayBean.getPartnerKey())
        .certPath(wxPayBean.getCertPath())
        .domain(wxPayBean.getDomain())
        .build();
}
```

## 3. 统一下单模板（NATIVE 为例）

```java
WxPayApiConfig config = WxPayApiConfigKit.getWxPayApiConfig();

Map<String, String> params = UnifiedOrderModel.builder()
    .appid(config.getAppId())
    .mch_id(config.getMchId())
    .nonce_str(WxPayKit.generateStr())
    .body("商品描述")
    .out_trade_no("商户订单号")      // 传实际单号，勿用随机串
    .total_fee("1000")               // 单位：分（整数）
    .spbill_create_ip(ip)
    .notify_url(config.getDomain() + "/wxPay/payNotify")
    .trade_type(TradeType.NATIVE.getTradeType())  // JSAPI/NATIVE/MWEB/APP
    .build()
    .createSign(config.getPartnerKey(), SignType.HMACSHA256);

String xmlResult = WxPayApi.pushOrder(false, params);
Map<String, String> result = WxPayKit.xmlToMap(xmlResult);

// 必须双重校验 return_code 与 result_code
if (!WxPayKit.codeIsOk(result.get("return_code"))
    || !WxPayKit.codeIsOk(result.get("result_code"))) {
    throw new RuntimeException(result.get("return_msg"));
}
```

### 不同 trade_type 的后续处理

| trade_type | 场景 | 取值 | 后续 |
|---|---|---|---|
| `JSAPI` | 公众号/小程序（需 openid） | `prepay_id` | `WxPayKit.prepayIdCreateSign(prepayId, appId, partnerKey, SignType)`；小程序用 `miniAppPrepayIdCreateSign` |
| `APP` | App 支付 | `prepay_id` | `WxPayKit.appPrepayIdCreateSign(appId, mchId, prepayId, partnerKey, SignType)` |
| `MWEB` | H5 | `mweb_url` | 重定向；需构造 `scene_info`，其中 `wap_url` 域名必须先在商户平台"产品中心-开发配置"添加 |
| `NATIVE` | 扫码 | `code_url` | 用 `QrCodeKit.encode` 生成二维码图片 |

JSAPI/MWEB 场景 openid 需通过网页授权获取（`request.getSession().getAttribute("openId")` 或授权流程）。

## 4. 支付异步回调（必须验签 + 幂等）

```java
@RequestMapping("/payNotify")
@ResponseBody
public String payNotify(HttpServletRequest request) {
    String xmlMsg = HttpKit.readData(request);
    Map<String, String> params = WxPayKit.xmlToMap(xmlMsg);
    // 验签类型必须与统一下单一致
    if (WxPayKit.verifyNotify(params,
            WxPayApiConfigKit.getWxPayApiConfig().getPartnerKey(), SignType.HMACSHA256)) {
        if (WxPayKit.codeIsOk(params.get("return_code"))) {
            // TODO 更新订单（同一订单可能收到多次通知，必须先判断订单状态做幂等）
            Map<String, String> xml = new HashMap<>(2);
            xml.put("return_code", "SUCCESS");
            xml.put("return_msg", "OK");
            return WxPayKit.toXml(xml);  // 必须 return XML，否则微信会重复通知
        }
    }
    return null;
}
```

## 5. 退款（需要证书）

```java
Map<String, String> params = RefundModel.builder()
    .appid(config.getAppId())
    .mch_id(config.getMchId())
    .nonce_str(WxPayKit.generateStr())
    .transaction_id(transactionId)   // 与 out_trade_no 二选一
    .out_refund_no(WxPayKit.generateStr())
    .total_fee("100")                // 原订单金额，分
    .refund_fee("100")               // 退款金额，分
    .notify_url(refundNotifyUrl)
    .build()
    .createSign(config.getPartnerKey(), SignType.MD5);

String result = WxPayApi.orderRefund(false, params, config.getCertPath(), config.getMchId());
```

退款回调需解密：`WxPayKit.decryptData(params.get("req_info"), partnerKey)`。

## 6. 常用 API 清单

| API | 说明 |
|---|---|
| `WxPayApi.pushOrder(false, params)` | 统一下单 |
| `WxPayApi.orderQuery(params)` | 订单查询（`OrderQueryModel`） |
| `WxPayApi.orderRefund(...)` | 退款（需证书） |
| `WxPayApi.orderRefundQuery(false, params)` | 退款查询（`RefundQueryModel`） |
| `WxPayApi.microPay(false, params)` | 刷卡支付（`MicroPayModel`）；`err_code=USERPAYING` 时轮询查询订单 |
| `WxPayApi.transfers(params, certPath, mchId)` | 企业付款到零钱（需证书，`TransferModel`） |
| `WxPayApi.getTransferInfo(...)` | 查询企业付款 |
| `WxPayApi.sendRedPack(params, certPath, mchId)` | 现金红包（需证书，`SendRedPackModel`） |
| `WxPayApi.profitSharing(...)` | 分账（`ProfitSharingModel`/`ReceiverModel`） |
| `WxPayApi.getPublicKey(...)` / `payBank(...)` | 付款到银行卡（RSA 公钥加密卡号/姓名） |

## 7. V2 踩坑

1. 回调是 XML，用 `HttpKit.readData(request)` 读报文。
2. `notify_url` 外网可访问，本地调试用内网穿透。
3. 退款/转账/红包不传 `certPath` 会失败。
4. H5 支付 `scene_info` 的 `wap_url` 未在商户平台配置会报错。
5. 验签失败先确认 `partnerKey` 是 API 密钥而非 AppSecret。
