package com.example.pay.controller;

import com.alipay.api.AlipayApiException;
import com.alipay.api.domain.AlipayTradePagePayModel;
import com.alipay.api.internal.util.AlipaySignature;
import com.ijpay.alipay.AliPayApi;
import com.ijpay.alipay.AliPayApiConfigKit;
import com.ijpay.core.enums.SignType;
import com.ijpay.core.enums.TradeType;
import com.ijpay.core.kit.HttpKit;
import com.ijpay.core.kit.WxPayKit;
import com.example.pay.config.AliPayProperties;
import com.example.pay.config.WxPayProperties;
import com.ijpay.wxpay.WxPayApi;
import com.ijpay.wxpay.WxPayApiConfig;
import com.ijpay.wxpay.WxPayApiConfigKit;
import com.ijpay.wxpay.model.RefundModel;
import com.ijpay.wxpay.model.UnifiedOrderModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.HashMap;
import java.util.Map;

/**
 * 支付 Controller（模板：微信 V2 扫码支付 + 支付宝电脑网站支付）
 *
 * 使用前：
 * 1. 修改包名与 Properties 导入
 * 2. 金额从业务订单读取，此处示例值仅为演示（微信分、支付宝元）
 * 3. 回调中的 TODO 必须实现幂等的订单状态更新
 */
@Controller
public class PayController {

    @Autowired
    private WxPayProperties wxPayProperties;

    @Autowired
    private AliPayProperties aliPayProperties;

    // ==================== 微信支付 V2 ====================

    /**
     * 扫码支付（NATIVE）：返回 code_url，前端生成二维码
     */
    @RequestMapping("/wxPay/scanPay")
    @ResponseBody
    public String scanPay(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        WxPayApiConfig config = WxPayApiConfigKit.getWxPayApiConfig();

        Map<String, String> params = UnifiedOrderModel.builder()
            .appid(config.getAppId())
            .mch_id(config.getMchId())
            .nonce_str(WxPayKit.generateStr())
            .body("商品描述")
            .out_trade_no("业务订单号")           // TODO 替换为实际商户订单号
            .total_fee("1000")                    // TODO 单位：分
            .spbill_create_ip(ip)
            .notify_url(config.getDomain() + "/wxPay/payNotify")
            .trade_type(TradeType.NATIVE.getTradeType())
            .build()
            .createSign(config.getPartnerKey(), SignType.HMACSHA256);

        String xmlResult = WxPayApi.pushOrder(false, params);
        Map<String, String> result = WxPayKit.xmlToMap(xmlResult);

        // 必须双重校验 return_code 与 result_code
        if (!WxPayKit.codeIsOk(result.get("return_code"))
            || !WxPayKit.codeIsOk(result.get("result_code"))) {
            return "error:" + result.get("return_msg");
        }
        // 前端用 code_url 生成二维码；JSAPI/APP/MWEB 的后续处理见 skill 文档
        return result.get("code_url");
    }

    /**
     * 微信支付异步回调（XML，必须验签 + 幂等）
     */
    @RequestMapping("/wxPay/payNotify")
    @ResponseBody
    public String wxPayNotify(HttpServletRequest request) {
        String xmlMsg = HttpKit.readData(request);
        Map<String, String> params = WxPayKit.xmlToMap(xmlMsg);

        // 验签类型必须与统一下单一致
        if (WxPayKit.verifyNotify(params,
            WxPayApiConfigKit.getWxPayApiConfig().getPartnerKey(), SignType.HMACSHA256)) {
            if (WxPayKit.codeIsOk(params.get("return_code"))) {
                // TODO 幂等更新订单（同一订单可能收到多次通知，先查订单状态）
                Map<String, String> xml = new HashMap<>(2);
                xml.put("return_code", "SUCCESS");
                xml.put("return_msg", "OK");
                return WxPayKit.toXml(xml);  // 必须返回 XML，否则微信重复通知
            }
        }
        return null;
    }

    /**
     * 微信退款（需要 p12 证书）
     */
    @RequestMapping("/wxPay/refund")
    @ResponseBody
    public String refund(@RequestParam(value = "outTradeNo") String outTradeNo) {
        WxPayApiConfig config = WxPayApiConfigKit.getWxPayApiConfig();

        Map<String, String> params = RefundModel.builder()
            .appid(config.getAppId())
            .mch_id(config.getMchId())
            .nonce_str(WxPayKit.generateStr())
            .out_trade_no(outTradeNo)
            .out_refund_no(WxPayKit.generateStr())
            .total_fee("1000")               // TODO 原订单金额，分
            .refund_fee("1000")              // TODO 退款金额，分
            .build()
            .createSign(config.getPartnerKey(), SignType.MD5);

        return WxPayApi.orderRefund(false, params, config.getCertPath(), config.getMchId());
    }

    // ==================== 支付宝 ====================

    /**
     * 电脑网站支付（页面表单自动提交跳转到支付宝）
     */
    @RequestMapping("/aliPay/pcPay")
    @ResponseBody
    public void pcPay(HttpServletResponse response) throws Exception {
        String notifyUrl = aliPayProperties.getDomain() + "/aliPay/notifyUrl";
        String returnUrl = aliPayProperties.getDomain() + "/aliPay/returnUrl";

        AlipayTradePagePayModel model = new AlipayTradePagePayModel();
        model.setOutTradeNo("业务订单号");      // TODO 替换为实际商户订单号
        model.setTotalAmount("88.88");         // TODO 单位：元（两位小数）
        model.setSubject("订单标题");
        model.setProductCode("FAST_INSTANT_TRADE_PAY");

        AliPayApi.tradePage(response, model, notifyUrl, returnUrl);
    }

    /**
     * 支付宝异步回调（必须返回 "success" 字符串，注意幂等）
     */
    @RequestMapping("/aliPay/notifyUrl")
    @ResponseBody
    public String aliPayNotify(HttpServletRequest request) {
        try {
            Map<String, String> params = AliPayApi.toMap(request);
            // 证书模式验签
            boolean ok = AlipaySignature.rsaCertCheckV1(params,
                aliPayProperties.getAliPayCertPath(), "UTF-8", "RSA2");
            // 普通公钥模式改为：
            // AlipaySignature.rsaCheckV1(params, aliPayProperties.getPublicKey(), "UTF-8", "RSA2");
            if (ok) {
                // TODO 幂等更新订单
                return "success";   // 支付宝收到 success 才停止重发
            }
            return "failure";
        } catch (AlipayApiException e) {
            return "failure";
        }
    }
}
