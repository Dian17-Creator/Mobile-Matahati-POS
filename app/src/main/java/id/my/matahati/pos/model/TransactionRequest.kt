package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName

data class TransactionRequest(
    @SerializedName("nid") val nid: Int? = null,
    @SerializedName("nid_customer") val nidCustomer: Int?,
    @SerializedName("nid_outlet") val nidOutlet: Int,
    @SerializedName("nid_user") val nidUser: Int? = null,
    @SerializedName("nid_payment") val nidPayment: String?,
    @SerializedName("nid_payment_dual") val nidPaymentDual: String? = null,
    @SerializedName("ndp_amount") val dpAmount: Double? = null,
    @SerializedName("nid_voucher") val nidVoucher: Int?,
    @SerializedName("cname_customer") val customerName: String?,
    @SerializedName("cordertype") val orderType: String?,
    @SerializedName("nvisitor") val visitorCount: Int = 1, // Default 1
    @SerializedName("ctable") val tableName: String?,
    @SerializedName("ndiscount") val discount: Double,
    @SerializedName("ntax") val tax: Double,
    @SerializedName("npaid") val paidAmount: Double,
    @SerializedName("ccancel_note") val cancelNote: String? = null,
    @SerializedName("cnote") val orderNote: String? = null,
    @SerializedName("cremark") val orderRemark: String? = null,
    @SerializedName("cstatus") val status: String? = null,
    @SerializedName("ctransaction_category") val transactionCategory: String = "OFFLINE",
    @SerializedName("btax_exempt") val isTaxExempt: Boolean = false,
    @SerializedName("nshipping_cost") val shippingCost: Double? = null,
    @SerializedName("ccourier") val courier: String? = null,
    @SerializedName("pass_key") val passKey: String? = null,
    @SerializedName("loyalty_redemptions") val loyaltyRedemptions: List<LoyaltyRedemptionRequest>? = null,
    @SerializedName("loyalty_client_ref") val loyaltyClientRef: String? = null,
    /** Kunci idempotensi: percobaan ulang atas checkout yang sama dikenali backend dan tidak membuat transaksi ganda. */
    @SerializedName("client_request_id") val clientRequestId: String? = null,
    @SerializedName("details") val details: List<TransactionDetailRequest>
)

data class TransactionDetailRequest(
    @SerializedName("nid_product") val productId: String,
    @SerializedName("nqty") val quantity: Int,
    @SerializedName("cnote") val note: String?,
    /** Jumlah yang sudah dikirim ke dapur; backend memakainya sebagai pemicu layar Pesanan Real-Time. */
    @SerializedName("nqty_sent") val sentQuantity: Int? = null,
    @SerializedName("ftake_away") val takeAway: Int = 0
)

data class UpdateShippingRequest(
    @SerializedName("nshipping_cost") val shippingCost: Double,
    @SerializedName("ccourier") val courier: String? = null
)

data class VoidTransactionRequest(
    @SerializedName("cvoid_note") val voidNote: String,
    @SerializedName("pass_key") val passKey: String? = null
)

data class RefundTransactionRequest(
    @SerializedName("crefund_note") val refundNote: String,
    @SerializedName("pass_key") val passKey: String? = null
)

data class ItemVoidRefundRequestItem(
    @SerializedName("detail_id") val detailId: Int,
    @SerializedName("qty") val qty: Int
)

data class ItemVoidRefundRequest(
    @SerializedName("items") val items: List<ItemVoidRefundRequestItem>,
    @SerializedName("reason") val reason: String,
    @SerializedName("pass_key") val passKey: String? = null
)
