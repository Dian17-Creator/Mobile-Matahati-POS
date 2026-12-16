package id.my.matahati.pos.data.remote

import id.my.matahati.pos.model.CategoryResponse
import id.my.matahati.pos.model.CustomerResponse
import id.my.matahati.pos.model.LoginRequest
import id.my.matahati.pos.model.LoginResponse
import id.my.matahati.pos.model.OrderTypeResponse
import id.my.matahati.pos.model.PaymentMethodResponse
import id.my.matahati.pos.model.ProductResponse
import id.my.matahati.pos.model.VoucherResponse
import id.my.matahati.pos.model.BaseResponse
import id.my.matahati.pos.model.CashMovementRequest
import id.my.matahati.pos.model.CloseShiftRequest
import id.my.matahati.pos.model.DashboardResponse
import id.my.matahati.pos.model.OpenShiftRequest
import id.my.matahati.pos.model.ProductSalesSummaryResponse
import id.my.matahati.pos.model.DailyRecapResponse
import id.my.matahati.pos.model.ShiftResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("api/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @GET("api/user/outlets")
    suspend fun getUserOutlets(): Response<BaseResponse<List<id.my.matahati.pos.model.OutletItem>>>

    @GET("api/categories")
    suspend fun getCategories(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<CategoryResponse>

    @GET("api/products")
    suspend fun getProducts(
        @Query("nid_outlet") outletId: String? = null,
        @Query("nid_customer") customerId: String? = null
    ): Response<ProductResponse>

    @GET("api/customers")
    suspend fun getCustomers(
        @Query("nid_outlet") outletId: Int? = null,
        @Query("search") search: String? = null
    ): Response<CustomerResponse>

    @GET("api/customer-types")
    suspend fun getCustomerTypes(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<id.my.matahati.pos.model.CustomerTypeResponse>

    @POST("api/customers")
    suspend fun createCustomer(@Body request: id.my.matahati.pos.model.CreateCustomerRequest): Response<id.my.matahati.pos.model.SingleCustomerResponse>

    @GET("api/customers/{id}")
    suspend fun getCustomer(
        @Path("id") id: String
    ): Response<id.my.matahati.pos.model.SingleCustomerResponse>

    @retrofit2.http.PUT("api/pos/transactions/{id}/shipping")
    suspend fun updateTransactionShipping(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.UpdateShippingRequest
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @retrofit2.http.PUT("api/customers/{id}")
    suspend fun updateCustomer(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.CreateCustomerRequest
    ): Response<id.my.matahati.pos.model.SingleCustomerResponse>

    @GET("api/vouchers")
    suspend fun getVouchers(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<VoucherResponse>

    @GET("api/pos/loyalty/rewards")
    suspend fun getLoyaltyRewards(
        @Query("nid_outlet") outletId: Int,
        @Query("nid_customer") customerId: Int
    ): Response<id.my.matahati.pos.model.LoyaltyRewardsResponse>

    @GET("api/payment-methods")
    suspend fun getPaymentMethods(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<PaymentMethodResponse>

    @GET("api/pos-users")
    suspend fun getPosUsers(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<id.my.matahati.pos.model.PosUserResponse>

    @GET("api/pos/tax-settings")
    suspend fun getTaxSettings(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<id.my.matahati.pos.model.TaxSettingsResponse>

    @GET("api/pos/pass-key-settings")
    suspend fun getPassKeySettings(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<id.my.matahati.pos.model.PassKeySettingsResponse>

    @GET("api/pos/order-types")
    suspend fun getOrderTypes(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<OrderTypeResponse>

    @POST("api/pos/transactions")
    suspend fun submitTransaction(@Body request: id.my.matahati.pos.model.TransactionRequest): Response<id.my.matahati.pos.model.TransactionResponse>

    @POST("api/pos/transactions/{id}/pay")
    suspend fun settlePayment(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.SettlePaymentRequest,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @GET("api/pos/transactions")
    suspend fun getTransactions(
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null,
        @Query("search") search: String? = null,
        @Query("nid_outlet") outletId: String? = null,
        @Query("nid_payment") paymentId: String? = null,
        @Query("ctransaction_category") category: String? = null,
        @Query("status") status: String? = null
    ): Response<id.my.matahati.pos.model.TransactionHistoryResponse>

    @DELETE("api/pos/transactions/{id}")
    suspend fun deleteTransaction(
        @Path("id") id: String,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    // Shift Endpoints
    @GET("api/shifts/current")
    suspend fun getCurrentShift(
        @Query("nid_outlet") outletId: Int,
        @Query("ctransaction_category") category: String? = null,
        @Query("nid_user") userId: Int? = null
    ): Response<BaseResponse<ShiftResponse>>

    @POST("api/shifts/open")
    suspend fun openShift(
        @Body request: OpenShiftRequest
    ): Response<BaseResponse<ShiftResponse>>

    @POST("api/shifts/close")
    suspend fun closeShift(
        @Body request: CloseShiftRequest
    ): Response<BaseResponse<ShiftResponse>>

    @POST("api/shifts/cash-in")
    suspend fun cashIn(
        @Body request: CashMovementRequest
    ): Response<BaseResponse<ShiftResponse>>

    @POST("api/shifts/cash-out")
    suspend fun cashOut(
        @Body request: CashMovementRequest
    ): Response<BaseResponse<ShiftResponse>>

    @GET("api/shifts/history")
    suspend fun getShiftHistory(
        @Query("nid_outlet") outletId: Int?,
        @Query("date") date: String? = null,
        @Query("per_page") perPage: Int = 15,
        @Query("ctransaction_category") category: String? = null,
        @Query("nid_user") userId: Int? = null
    ): Response<BaseResponse<List<ShiftResponse>>>

    @GET("api/pos/transactions/{id}")
    suspend fun getTransactionDetail(
        @Path("id") id: String,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @POST("api/pos/transactions/{id}/finish")
    suspend fun markTransactionFinished(
        @Path("id") id: String,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    /** Daftar pesanan untuk layar dapur (aktif & riwayat hari ini). */
    @GET("api/pos/kitchen-orders")
    suspend fun getKitchenOrders(
        @Query("nid_outlet") outletId: String,
        @Query("date") date: String? = null
    ): Response<BaseResponse<id.my.matahati.pos.model.KitchenOrdersData>>

    /** Centang / batalkan centang satu item pesanan di layar dapur. */
    @POST("api/pos/kitchen-orders/{id}/items/{detailId}/check")
    suspend fun setKitchenItemServed(
        @Path("id") transactionId: Long,
        @Path("detailId") detailId: Long,
        @Body request: id.my.matahati.pos.model.KitchenItemCheckRequest
    ): Response<BaseResponse<id.my.matahati.pos.model.KitchenItemCheckData>>

    /** Tandai semua item pesanan sebagai terkirim ke dapur (dipakai setelah pesanan tersimpan/dibayar). */
    @POST("api/pos/kitchen-orders/{id}/send")
    suspend fun sendOrderToKitchen(
        @Path("id") transactionId: String,
        @Body request: id.my.matahati.pos.model.KitchenSendRequest
    ): Response<BaseResponse<id.my.matahati.pos.model.KitchenSendData>>

    @POST("api/pos/transactions/{id}/void")
    suspend fun voidTransaction(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.VoidTransactionRequest,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @POST("api/pos/transactions/{id}/refund")
    suspend fun refundTransaction(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.RefundTransactionRequest,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @POST("api/pos/transactions/{id}/items/void")
    suspend fun voidItemTransaction(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.ItemVoidRefundRequest,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @POST("api/pos/transactions/{id}/items/refund")
    suspend fun refundItemTransaction(
        @Path("id") id: String,
        @Body request: id.my.matahati.pos.model.ItemVoidRefundRequest,
        @Query("ctransaction_category") category: String? = null
    ): Response<id.my.matahati.pos.model.TransactionResponse>

    @GET("api/pos/dashboard")
    suspend fun getDashboard(
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("nid_outlet") outletId: Int? = null,
        @Query("ctransaction_category") category: String? = null
    ): Response<DashboardResponse>

    @GET("api/pos/reports/product-summary")
    suspend fun getProductSalesSummary(
        @Query("date_from") dateFrom: String,
        @Query("date_to") dateTo: String? = null,
        @Query("nid_outlet") outletId: Int? = null,
        @Query("ctransaction_category") category: String? = null
    ): Response<ProductSalesSummaryResponse>

    @GET("api/pos/reports/daily-recap")
    suspend fun getDailyRecap(
        @Query("nid_outlet") outletId: Int,
        @Query("date") date: String? = null
    ): Response<DailyRecapResponse>

    @GET("api/pos/resto-tables")
    suspend fun getRestoTables(
        @Query("nid_outlet") outletId: Int? = null
    ): Response<id.my.matahati.pos.model.RestoTableResponse>
}
