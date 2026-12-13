package com.example.ui.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AiUiState
import com.example.data.DropshipOrder
import com.example.data.OrderStatus
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardElevated
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCrimson
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextMuted
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright
import java.util.Locale

@Composable
fun DropshipAgentTab(
    orders: List<DropshipOrder>,
    adCopyState: AiUiState,
    onGenerateAdCopy: (String, String, String) -> Unit,
    onAddOrder: (String, String, Double, Double) -> Unit,
    onCycleOrderStatus: (String) -> Unit,
    onDeleteOrder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var sellPriceStr by rememberSaveable { mutableStateOf("49.99") }
    var cogsStr by rememberSaveable { mutableStateOf("14.50") }
    var adCpaStr by rememberSaveable { mutableStateOf("11.00") }
    var feePctStr by rememberSaveable { mutableStateOf("2.9") }

    val sell = sellPriceStr.toDoubleOrNull() ?: 0.0
    val cogs = cogsStr.toDoubleOrNull() ?: 0.0
    val cpa = adCpaStr.toDoubleOrNull() ?: 0.0
    val fee = sell * ((feePctStr.toDoubleOrNull() ?: 0.0) / 100.0)
    val netProfit = sell - cogs - cpa - fee
    val marginPct = if (sell > 0.0) (netProfit / sell) * 100.0 else 0.0
    val breakEvenRoas = if ((sell - cogs - fee) > 0.0) sell / (sell - cogs - fee) else 0.0

    var adProduct by rememberSaveable { mutableStateOf("") }
    var adAudience by rememberSaveable { mutableStateOf("") }
    var adAngle by rememberSaveable { mutableStateOf("Problem-Agitate-Solve") }

    var orderCustomer by rememberSaveable { mutableStateOf("") }
    var orderProduct by rememberSaveable { mutableStateOf("") }
    var orderRevenue by rememberSaveable { mutableStateOf("49.99") }
    var orderCost by rememberSaveable { mutableStateOf("14.50") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Margin & ROAS Calculator
        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Product Margin & ROAS Calculator", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropshipField("Sell ($)", sellPriceStr, { sellPriceStr = it }, true, Modifier.weight(1f))
                    DropshipField("COGS+Ship ($)", cogsStr, { cogsStr = it }, true, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropshipField("Ad CPA ($)", adCpaStr, { adCpaStr = it }, true, Modifier.weight(1f))
                    DropshipField("Gateway (%)", feePctStr, { feePctStr = it }, true, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NovaCardElevated)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Net Profit/Unit", style = MaterialTheme.typography.labelSmall, color = NovaTextSecondary)
                        Text(
                            String.format(Locale.US, "$%.2f", netProfit),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (netProfit >= 0) NovaEmerald else NovaCrimson
                        )
                    }
                    Column {
                        Text("Net Margin", style = MaterialTheme.typography.labelSmall, color = NovaTextSecondary)
                        Text(
                            String.format(Locale.US, "%.1f%%", marginPct),
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaCyan
                        )
                    }
                    Column {
                        Text("Break-Even ROAS", style = MaterialTheme.typography.labelSmall, color = NovaTextSecondary)
                        Text(
                            String.format(Locale.US, "%.2fx", breakEvenRoas),
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaAmber
                        )
                    }
                }
            }
        }

        // 2. Viral Ad Copy Generator
        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Viral Ad Copy Generator (DropPulse)", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                DropshipField("Product Name", adProduct, { adProduct = it }, false, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropshipField("Audience", adAudience, { adAudience = it }, false, Modifier.weight(1f))
                    DropshipField("Hook Angle", adAngle, { adAngle = it }, false, Modifier.weight(1f))
                }
                Button(
                    onClick = { onGenerateAdCopy(adProduct, adAudience, adAngle) },
                    colors = ButtonDefaults.buttonColors(containerColor = NovaVioletBright, contentColor = NovaObsidian),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dropship_generate_ad_button")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate Viral Hooks & Copy")
                }

                when (adCopyState) {
                    is AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NovaCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("DropPulse writing hooks...", style = MaterialTheme.typography.bodySmall, color = NovaCyan)
                    }
                    is AiUiState.Success -> Text(adCopyState.text, style = MaterialTheme.typography.bodyMedium, color = NovaTextPrimary)
                    is AiUiState.Error -> Text(adCopyState.message, style = MaterialTheme.typography.bodySmall, color = NovaCrimson)
                    else -> Unit
                }
            }
        }

        // 3. Order Tracker
        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val totalRev = orders.sumOf { it.revenueUsd }
                val totalProfit = orders.sumOf { it.revenueUsd - it.costUsd }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Order Tracker (${orders.size})", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                    Text(
                        text = "Rev ${String.format(Locale.US, "$%.0f", totalRev)} • Net ${String.format(Locale.US, "$%.0f", totalProfit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NovaEmerald
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropshipField("Customer", orderCustomer, { orderCustomer = it }, false, Modifier.weight(1f))
                    DropshipField("Product", orderProduct, { orderProduct = it }, false, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DropshipField("Rev ($)", orderRevenue, { orderRevenue = it }, true, Modifier.weight(1f))
                    DropshipField("Cost ($)", orderCost, { orderCost = it }, true, Modifier.weight(1f))
                    Button(
                        onClick = {
                            onAddOrder(
                                orderCustomer,
                                orderProduct,
                                orderRevenue.toDoubleOrNull() ?: 0.0,
                                orderCost.toDoubleOrNull() ?: 0.0
                            )
                            orderCustomer = ""
                            orderProduct = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("dropship_add_order_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Order", modifier = Modifier.size(18.dp))
                    }
                }

                if (orders.isEmpty()) {
                    Text(
                        "No orders logged yet. Add an order above to track fulfillment and net profit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NovaTextMuted
                    )
                } else {
                    orders.forEach { order ->
                        val statusColor = when (order.status) {
                            OrderStatus.PENDING -> NovaAmber
                            OrderStatus.SHIPPED -> NovaCyan
                            OrderStatus.DELIVERED -> NovaEmerald
                        }
                        Surface(
                            color = NovaCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${order.id} • ${order.customerName}", style = MaterialTheme.typography.titleSmall, color = NovaTextPrimary)
                                    Text(
                                        "${order.productName} | Net ${String.format(Locale.US, "$%.2f", order.revenueUsd - order.costUsd)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NovaTextSecondary
                                    )
                                }
                                Surface(
                                    color = statusColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onCycleOrderStatus(order.id) }
                                ) {
                                    Text(
                                        text = order.status.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                IconButton(onClick = { onDeleteOrder(order.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Order", tint = NovaTextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DropshipField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    numeric: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NovaCyan,
            unfocusedBorderColor = NovaBorderGlow,
            focusedContainerColor = NovaObsidian,
            unfocusedContainerColor = NovaObsidian,
            focusedTextColor = NovaTextPrimary,
            unfocusedTextColor = NovaTextPrimary,
            focusedLabelColor = NovaCyan,
            unfocusedLabelColor = NovaTextMuted
        ),
        modifier = modifier
    )
}
