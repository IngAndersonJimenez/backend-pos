package com.codevision.pos.domain.service.facturacion.lafactura;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public final class LaFacturaPayloads {

    private LaFacturaPayloads() { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaRequest(
            @JsonProperty("invoice") LaFacturaInvoice invoice) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaInvoice(
            @JsonProperty("prefix") String prefix,
            @JsonProperty("intID") String intID,
            @JsonProperty("issueDate") String issueDate,
            @JsonProperty("issueTime") String issueTime,
            @JsonProperty("dueDate") String dueDate,
            @JsonProperty("paymentType") String paymentType,
            @JsonProperty("paymentCode") String paymentCode,
            @JsonProperty("note1") String note1,
            @JsonProperty("note2") String note2,
            @JsonProperty("customer") LaFacturaCustomer customer,
            @JsonProperty("amounts") LaFacturaAmounts amounts,
            @JsonProperty("items") List<LaFacturaItem> items) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaCustomer(
            @JsonProperty("additionalAccountID") String additionalAccountID,
            @JsonProperty("name") String name,
            @JsonProperty("city") String city,
            @JsonProperty("countrySubentity") String countrySubentity,
            @JsonProperty("addressLine") String addressLine,
            @JsonProperty("documentNumber") String documentNumber,
            @JsonProperty("documentType") String documentType,
            @JsonProperty("telephone") String telephone,
            @JsonProperty("email") String email) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaAmounts(
            @JsonProperty("totalAmount") String totalAmount,
            @JsonProperty("discountAmount") String discountAmount,
            @JsonProperty("taxAmount") String taxAmount,
            @JsonProperty("payAmount") String payAmount) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaItem(
            @JsonProperty("quantity") String quantity,
            @JsonProperty("unitPrice") String unitPrice,
            @JsonProperty("total") String total,
            @JsonProperty("description") String description,
            @JsonProperty("brand") String brand,
            @JsonProperty("model") String model,
            @JsonProperty("code") String code,
            @JsonProperty("allowance") List<LaFacturaAllowance> allowance,
            @JsonProperty("taxes") List<LaFacturaTax> taxes) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaAllowance(
            @JsonProperty("charge") String charge,
            @JsonProperty("reasonCode") String reasonCode,
            @JsonProperty("description") String description,
            @JsonProperty("baseAmount") String baseAmount,
            @JsonProperty("amount") String amount) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaTax(
            @JsonProperty("ID") String id,
            @JsonProperty("taxAmount") String taxAmount,
            @JsonProperty("percent") String percent) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaVerifyRequest(
            @JsonProperty("verifyStatus") LaFacturaVerifyStatus verifyStatus,
            @JsonProperty("mode") String mode) { }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LaFacturaVerifyStatus(
            @JsonProperty("tascode") String tascode) { }
}
