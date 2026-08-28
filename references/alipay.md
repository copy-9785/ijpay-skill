# 支付宝 API 参考

IJPay 支付宝模块封装的是官方 OpenAPI（`com.alipay.api` 体系，RSA2 签名）。

## 1. 配置

在 `application.yml` 中追加（yml 方式无需 `@PropertySource`，Spring Boot 自动按 prefix 绑定）：

```yaml
alipay:
  appId: 应用appId
  privateKey: 应用私钥 # 一行式（去掉 PEM 头尾与换行），建议用引号包裹
  publicKey: 支付宝公钥 # 普通公钥模式
  appCertPath: 应用公钥证书路径 # 证书模式
  aliPayCertPath: 支付宝公钥证书路径 # 证书模式
  aliPayRootCertPath: 支付宝根证书路径 # 证书模式
  serverUrl: https://openapi.alipay.com/gateway.do
  domain: https://xxx.com # 外网域名
```

> - 沙箱网关：`https://openapi.alipaydev.com/gateway.do`
> - `publicKey` 是**支付宝公钥**（由应用公钥上传开放平台换取），不是应用公钥。
> - 私钥/公钥是 base64（含 `+/=`），yml 中建议整体加单引号或双引号包裹，避免特殊字符解析问题；PEM 格式多行密钥需先合并为一行。
> - 证书模式下公私钥在 CSR 目录。

配置 Bean 见 `templates/AliPayProperties.java`（`@ConfigurationProperties(prefix = "alipay")`，注意已去掉 `@PropertySource`）。

## 2. 构建 AliPayApiConfig

```java
AliPayApiConfig config = AliPayApiConfig.builder()
    .setAppId(aliPayBean.getAppId())
    .setAliPayPublicKey(aliPayBean.getPublicKey())
    .setPrivateKey(aliPayBean.getPrivateKey())
    .setCharset("UTF-8")
    .setSignType("RSA2")
    .setServiceUrl(aliPayBean.getServerUrl())
    // 证书模式（推荐）需额外 set 三个证书路径，并以 buildByCert() 结尾：
    .setAppCertPath(aliPayBean.getAppCertPath())
    .setAliPayCertPath(aliPayBean.getAliPayCertPath())
    .setAliPayRootCertPath(aliPayBean.getAliPayRootCertPath())
    .buildByCert();
    // 普通公钥模式：去掉三个 setCertPath，直接 .build()
```

`build()`/`buildByCert()` 会自动注册进 `AliPayApiConfigKit`。单商户直接启动时构建（见 `templates/AliPayConfiguration.java`）；多商户参考 Demo 的 `AbstractAliPayApiController` + `AliPayInterceptor`（注册到 `/aliPay/**`，`AliPayApiConfigKit.setThreadLocalAliPayApiConfig(...)`）模式，与微信 V2 拦截器模式对称。

## 3. 常用支付方式

```java
// 电脑网站支付（响应输出 form 表单自动提交跳转）
AlipayTradePagePayModel model = new AlipayTradePagePayModel();
model.setOutTradeNo(outTradeNo);
model.setTotalAmount("88.88");          // 单位：元（两位小数字符串）
model.setSubject("订单标题");
model.setProductCode("FAST_INSTANT_TRADE_PAY");
AliPayApi.tradePage(response, model, notifyUrl, returnUrl);

// 手机网站支付
// AlipayTradeWapPayModel + ProductCode "QUICK_WAP_PAY"
// → AliPayApi.wapPay(response, model, returnUrl, notifyUrl)

// App 支付（返回 orderInfo 字符串给客户端拉起支付）
// AlipayTradeAppPayModel + ProductCode "QUICK_MSECURITY_PAY"
// → AliPayApi.appPayToResponse(model, notifyUrl).getBody()

// 扫码支付/当面付（响应中取 qr_code）
// AlipayTradePrecreateModel
// → AliPayApi.tradePrecreatePayToResponse(model, notifyUrl).getBody()

// 退款
// AlipayTradeRefundModel → AliPayApi.tradeRefundToResponse(model).getBody()

// 交易查询（outTradeNo 与 tradeNo 二选一）
// AlipayTradeQueryModel → AliPayApi.tradeQueryToResponse(model).getBody()

// 撤销 / 关闭 / 结算
// AlipayTradeCancelModel → AliPayApi.tradeCancelToResponse(model).getBody()
// AlipayTradeCloseModel  → AliPayApi.tradeCloseToResponse(model).getBody()
// AlipayTradeOrderSettleModel → AliPayApi.tradeOrderSettleToResponse(model).getBody()
```

转账类：

```java
// 单笔转账到支付宝账户（旧）
// AlipayFundTransToaccountTransferModel → AliPayApi.transferToResponse(model).getBody()

// 统一转账（新）
AlipayFundTransUniTransferModel model = new AlipayFundTransUniTransferModel();
model.setOutBizNo(outBizNo);
model.setTransAmount("1.00");            // 单位：元
model.setProductCode("TRANS_ACCOUNT_NO_PWD");
model.setBizScene("DIRECT_TRANSFER");
Participant payeeInfo = new Participant();
payeeInfo.setIdentity("收款方账号");
payeeInfo.setIdentityType("ALIPAY_LOGON_ID");
model.setPayeeInfo(payeeInfo);
// → AliPayApi.uniTransferToResponse(model, null).getBody()

// 转账查询：AlipayFundTransCommonQueryModel → AliPayApi.transCommonQueryToResponse(model, null)
// 账户余额查询：AlipayFundAccountQueryModel → AliPayApi.accountQueryToResponse(model, null)
```

其他：`AliPayApi.billDownloadUrlQuery`（对账单下载）、`AliPayApi.authOrderFreezeToResponse`（资金授权冻结）、`AliPayApi.getOauth2Url`（应用授权）。

## 4. 异步回调（返回 "success" 字符串）

```java
@RequestMapping("/notify_url")
@ResponseBody
public String notifyUrl(HttpServletRequest request) {
    Map<String, String> params = AliPayApi.toMap(request);
    // 普通公钥模式验签
    boolean ok = AlipaySignature.rsaCheckV1(params, aliPayBean.getPublicKey(), "UTF-8", "RSA2");
    // 证书模式验签
    // boolean ok = AlipaySignature.rsaCertCheckV1(params, aliPayBean.getAliPayCertPath(), "UTF-8", "RSA2");
    if (ok) {
        // TODO 幂等更新订单（同一订单可能收到多次通知）
        return "success";   // 支付宝收到 success 才停止重发
    }
    return "failure";
}
```

同步回调 `return_url` 为 GET 请求，验签方式相同（`rsaCheckV1` / `rsaCertCheckV1`）。

## 5. 支付宝踩坑

1. 金额单位是**元**（保留两位小数的字符串），与微信（分）相反。
2. 验签失败九成是用错了密钥：应使用**支付宝公钥**（普通模式）或**支付宝公钥证书**（证书模式），不是应用公钥/私钥。
3. 证书模式必须 `buildByCert()` 结尾，三个证书路径缺一不可。
4. 回调返回值必须是纯字符串 `success`/`failure`，不能包 JSON。
5. `notify_url`/`return_url` 拼接自 `domain`，必须外网可访问。
6. App 支付返回的 orderInfo 是签名后的完整串，客户端直接用它拉起支付，不要再自行拼接。
