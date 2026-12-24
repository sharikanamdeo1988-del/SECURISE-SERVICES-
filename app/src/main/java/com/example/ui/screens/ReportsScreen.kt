package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.AttendanceLog
import com.example.data.GatePass
import com.example.data.OnboardingRecord
import com.example.data.PatrolLog
import com.example.data.TankerLog
import com.example.data.WaterMotorLog
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.ErpCard
import com.example.ui.components.ReportActionButtons
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.util.ReportExporter
import com.example.util.ReportTable

private data class ReportEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val count: Int,
    val builder: () -> ReportTable
)

@Composable
fun ReportsScreen(
    orgName: String,
    branchLabel: String,
    activeRole: ActiveSessionRole,
    attendance: List<AttendanceLog>,
    patrolLogs: List<PatrolLog>,
    tankers: List<TankerLog>,
    waterLogs: List<WaterMotorLog>,
    gatePasses: List<GatePass>,
    onboarding: List<OnboardingRecord>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val canDownload = activeRole.canDownloadReports

    val entries = listOf(
        ReportEntry(
            "Employee Attendance Report",
            "Punch in/out times, shifts, durations & status",
            Icons.Outlined.FactCheck,
            attendance.size
        ) { ReportExporter.buildAttendanceReport(orgName, branchLabel, attendance) },
        ReportEntry(
            "Night Patrolling Report",
            "Located area check-ins, guards, issues & remarks",
            Icons.Outlined.Nightlight,
            patrolLogs.size
        ) { ReportExporter.buildPatrolReport(orgName, branchLabel, patrolLogs) },
        ReportEntry(
            "Water Tanker Management Report",
            "Auto trip count, vehicle no, vendor & capacity",
            Icons.Outlined.LocalShipping,
            tankers.size
        ) { ReportExporter.buildTankerReport(orgName, branchLabel, tankers) },
        ReportEntry(
            "Water Level & Motor Report",
            "Assistant time checks & pump runtime calculation",
            Icons.Outlined.WaterDrop,
            waterLogs.size
        ) { ReportExporter.buildWaterMotorReport(orgName, branchLabel, waterLogs) },
        ReportEntry(
            "Visit / Visitor Register Report",
            "Visitor-only entry records & host approvals",
            Icons.Outlined.Groups,
            gatePasses.count { it.passType == "VISITOR" }
        ) { ReportExporter.buildGatePassReport(orgName, branchLabel, gatePasses, visitorsOnly = true) },
        ReportEntry(
            "Gate Pass Report (All Types)",
            "Visitor, Vendor, Works & Delivery passes",
            Icons.Outlined.Shield,
            gatePasses.size
        ) { ReportExporter.buildGatePassReport(orgName, branchLabel, gatePasses, visitorsOnly = false) },
        ReportEntry(
            "Employee Pre-Joining Details Report",
            "Aadhaar, PAN, UAN, ESIC, bank & approval status",
            Icons.Outlined.Badge,
            onboarding.size
        ) { ReportExporter.buildOnboardingReport(orgName, branchLabel, onboarding) }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandLogoBadge(
                        modifier = Modifier.size(width = 66.dp, height = 56.dp),
                        cornerRadius = 10.dp,
                        innerPadding = 3.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Reports Center (PDF & Excel)",
                            style = MaterialTheme.typography.titleMedium,
                            color = SlateNavy900
                        )
                        Text(
                            "Branch scope: $branchLabel · Branded with official logo",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
            }
        }

        if (!canDownload) {
            item {
                ErpCard(containerColor = AmberSoft, borderColor = AmberWarning.copy(alpha = 0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberWarning)
                        Text(
                            "Your active role (${activeRole.permission.label}) is View Only. Ask Super Admin to enable report downloads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateNavy900
                        )
                    }
                }
            }
        }

        items(entries) { entry ->
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(entry.icon, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                        Text("${entry.subtitle} · ${entry.count} rows", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
                Spacer(Modifier.height(10.dp))
                ReportActionButtons(
                    enabled = canDownload,
                    onPdf = {
                        ReportExporter.exportAndSharePdf(context, entry.builder())
                            .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                    },
                    onExcel = {
                        ReportExporter.exportAndShareExcel(context, entry.builder())
                            .onFailure { onShowMessage("Excel export failed: ${it.localizedMessage}") }
                    }
                )
            }
        }
    }
}
