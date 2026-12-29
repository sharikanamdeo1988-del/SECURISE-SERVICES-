package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.OnboardingRecord
import com.example.data.OnboardingStatus
import com.example.data.UserRole
import com.example.ui.components.CredentialEditorDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PhotoCaptureField
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignaturePadField
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.util.CredentialManagerUtil
import com.example.util.ExternalActions
import com.example.util.IdCardGenerator

@Composable
fun OnboardingScreen(
    orgName: String,
    emergencyPhone: String,
    apkDownloadUrl: String = "",
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    employees: List<Employee>,
    records: List<OnboardingRecord>,
    onSubmit: (OnboardingRecord) -> Unit,
    onUpdateStatus: (OnboardingRecord, OnboardingStatus, String, String) -> Unit,
    onCreateEmployee: (Employee, String?) -> Unit,
    onUpdateEmployeeCredentials: (Employee, String, String, String?, Boolean, String?) -> Unit,
    onDelete: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var credentialRecord by remember { mutableStateOf<OnboardingRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Pre-Onboarding") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Approvals & IDs (${records.size})") })
        }

        if (selectedTab == 0) {
            var fullName by remember { mutableStateOf("") }
            var phone by remember { mutableStateOf("") }
            var email by remember { mutableStateOf("") }
            var designation by remember { mutableStateOf("") }
            var bloodGroup by remember { mutableStateOf("") }
            var dob by remember { mutableStateOf("") }
            var branch by remember(branches) { mutableStateOf(branches.firstOrNull()) }

            var prevCompany by remember { mutableStateOf("") }
            var prevRole by remember { mutableStateOf("") }
            var prevExp by remember { mutableStateOf("") }
            var leavingReason by remember { mutableStateOf("") }

            var aadhaarNo by remember { mutableStateOf("") }
            var panNo by remember { mutableStateOf("") }
            var uanNo by remember { mutableStateOf("") }
            var esicNo by remember { mutableStateOf("") }

            var famName by remember { mutableStateOf("") }
            var famRel by remember { mutableStateOf("") }
            var famAge by remember { mutableStateOf("") }
            val familyList = remember { mutableStateListOf<String>() }

            var rel1Name by remember { mutableStateOf("") }
            var rel1Phone by remember { mutableStateOf("") }
            var rel1Addr by remember { mutableStateOf("") }
            var rel2Name by remember { mutableStateOf("") }
            var rel2Phone by remember { mutableStateOf("") }
            var rel2Addr by remember { mutableStateOf("") }

            var bankHolder by remember { mutableStateOf("") }
            var bankAccount by remember { mutableStateOf("") }
            var bankIfsc by remember { mutableStateOf("") }
            var bankName by remember { mutableStateOf("") }

            var profilePhoto by remember { mutableStateOf("") }
            var aadhaarPhoto by remember { mutableStateOf("") }
            var panPhoto by remember { mutableStateOf("") }
            var educationPhoto by remember { mutableStateOf("") }
            var policePhoto by remember { mutableStateOf("") }
            var bankPhoto by remember { mutableStateOf("") }

            var empSig by remember { mutableStateOf("") }
            var officerSig by remember { mutableStateOf("") }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ErpCard {
                        SectionHeader("1. Personal & Contact Details")
                        Spacer(Modifier.height(6.dp))
                        PhotoCaptureField("Employee Passport Photo", profilePhoto, "docs", "profile", { profilePhoto = it }, onShowMessage)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile No *") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation *") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = bloodGroup, onValueChange = { bloodGroup = it.uppercase() }, label = { Text("Blood Group") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = dob, onValueChange = { dob = it }, label = { Text("DOB (DD/MM/YYYY)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        if (branches.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            PickerDropdownField("Branch", branch?.name ?: "Select Branch", branches, { it.name }, { branch = it })
                        }
                    }
                }

                item {
                    ErpCard {
                        SectionHeader("2. Statutory IDs & Previous Company")
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = aadhaarNo, onValueChange = { aadhaarNo = it }, label = { Text("Aadhaar No *") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = panNo, onValueChange = { panNo = it.uppercase() }, label = { Text("PAN Card No *") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = uanNo, onValueChange = { uanNo = it }, label = { Text("UAN Number") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = esicNo, onValueChange = { esicNo = it }, label = { Text("ESIC Number") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 8.dp))
                        OutlinedTextField(value = prevCompany, onValueChange = { prevCompany = it }, label = { Text("Previous Company Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = prevRole, onValueChange = { prevRole = it }, label = { Text("Previous Role") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = prevExp, onValueChange = { prevExp = it }, label = { Text("Experience") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = leavingReason, onValueChange = { leavingReason = it }, label = { Text("Reason for Leaving") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }

                item {
                    ErpCard {
                        SectionHeader("3. Family Details (Multiple)", "${familyList.size} added")
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = famName, onValueChange = { famName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1.3f))
                            OutlinedTextField(value = famRel, onValueChange = { famRel = it }, label = { Text("Relation") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = famAge, onValueChange = { famAge = it.filter(Char::isDigit) }, label = { Text("Age") }, singleLine = true, modifier = Modifier.weight(0.6f))
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                if (famName.isNotBlank() && famRel.isNotBlank() && familyList.size < 15) {
                                    familyList.add("${famName.trim()} | ${famRel.trim()} | ${famAge.ifBlank { "—" }}")
                                    famName = ""; famRel = ""; famAge = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Family Member")
                        }
                        familyList.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(entry, style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                IconButton(onClick = { familyList.removeAt(idx) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }

                item {
                    ErpCard {
                        SectionHeader("4. Two Relatives / References")
                        Spacer(Modifier.height(6.dp))
                        Text("Relative 1", style = MaterialTheme.typography.labelMedium, color = SapphirePrimary)
                        OutlinedTextField(value = rel1Name, onValueChange = { rel1Name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = rel1Phone, onValueChange = { rel1Phone = it }, label = { Text("Contact Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = rel1Addr, onValueChange = { rel1Addr = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("Relative 2", style = MaterialTheme.typography.labelMedium, color = SapphirePrimary)
                        OutlinedTextField(value = rel2Name, onValueChange = { rel2Name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = rel2Phone, onValueChange = { rel2Phone = it }, label = { Text("Contact Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = rel2Addr, onValueChange = { rel2Addr = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    }
                }

                item {
                    ErpCard {
                        SectionHeader("5. Bank Account Details")
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = bankHolder, onValueChange = { bankHolder = it }, label = { Text("Account Holder Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = bankAccount, onValueChange = { bankAccount = it }, label = { Text("Account Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = bankIfsc, onValueChange = { bankIfsc = it.uppercase() }, label = { Text("IFSC Code *") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name *") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    ErpCard {
                        SectionHeader("6. Required Documents", "Upload & remove photo proofs")
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PhotoCaptureField("Aadhaar Card Photo", aadhaarPhoto, "docs", "aadhaar", { aadhaarPhoto = it }, onShowMessage)
                            PhotoCaptureField("PAN Card Photo", panPhoto, "docs", "pan", { panPhoto = it }, onShowMessage)
                            PhotoCaptureField("Education Certificate Photo", educationPhoto, "docs", "edu", { educationPhoto = it }, onShowMessage)
                            PhotoCaptureField("Police Verification Photo", policePhoto, "docs", "police", { policePhoto = it }, onShowMessage)
                            PhotoCaptureField("Bank Account / Passbook Photo", bankPhoto, "docs", "bank", { bankPhoto = it }, onShowMessage)
                        }
                    }
                }

                item {
                    ErpCard {
                        SectionHeader("7. Signatures & Submit")
                        Spacer(Modifier.height(8.dp))
                        SignaturePadField("Employee Signature", empSig, "emp_sig") { empSig = it }
                        Spacer(Modifier.height(12.dp))
                        SignaturePadField("Field Officer Signature", officerSig, "officer_sig") { officerSig = it }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (fullName.isBlank() || phone.isBlank() || aadhaarNo.isBlank() || panNo.isBlank() || bankAccount.isBlank()) {
                                    onShowMessage("Please complete Name, Mobile, Aadhaar, PAN & Bank Account.")
                                    return@Button
                                }
                                onSubmit(
                                    OnboardingRecord(
                                        fullName = fullName,
                                        phone = phone,
                                        email = email,
                                        designation = designation.ifBlank { "Security Officer" },
                                        branchId = branch?.id.orEmpty(),
                                        branchName = branch?.name ?: "Main Site",
                                        bloodGroup = bloodGroup,
                                        dob = dob,
                                        prevCompany = prevCompany,
                                        prevRole = prevRole,
                                        prevExperience = prevExp,
                                        leavingReason = leavingReason,
                                        aadhaarNo = aadhaarNo,
                                        panNo = panNo,
                                        uanNo = uanNo,
                                        esicNo = esicNo,
                                        familyMembers = familyList.toList(),
                                        rel1Name = rel1Name,
                                        rel1Phone = rel1Phone,
                                        rel1Address = rel1Addr,
                                        rel2Name = rel2Name,
                                        rel2Phone = rel2Phone,
                                        rel2Address = rel2Addr,
                                        bankHolder = bankHolder.ifBlank { fullName },
                                        bankAccount = bankAccount,
                                        bankIfsc = bankIfsc,
                                        bankName = bankName,
                                        profilePhotoPath = profilePhoto,
                                        aadhaarPhotoPath = aadhaarPhoto,
                                        panPhotoPath = panPhoto,
                                        educationPhotoPath = educationPhoto,
                                        policePhotoPath = policePhoto,
                                        bankPhotoPath = bankPhoto,
                                        empSigPath = empSig,
                                        officerSigPath = officerSig,
                                        status = OnboardingStatus.PENDING_APPROVAL.name
                                    )
                                )
                                selectedTab = 1
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_onboarding_button")
                        ) {
                            Text("Submit for Admin Approval")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        "Onboarding Approvals & ID Cards",
                        "Approving automatically adds employee & generates ID card PDF"
                    )
                }

                if (records.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Badge,
                            title = "No pre-onboarding records yet",
                            body = "Submit the pre-onboarding form to route records for approval and ID card generation."
                        )
                    }
                } else {
                    items(records, key = { it.id }) { rec ->
                        val st = OnboardingStatus.fromRaw(rec.status)
                        val docsCount = listOf(
                            rec.aadhaarPhotoPath, rec.panPhotoPath, rec.educationPhotoPath,
                            rec.policePhotoPath, rec.bankPhotoPath
                        ).count { it.isNotBlank() }

                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(rec.employeeCode, style = MonoCodeStyle, color = SapphirePrimary)
                                    Text(rec.fullName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    Text("${rec.designation} · ${rec.branchName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text("Mobile: ${rec.phone} · Docs: $docsCount/5", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text("Bank: ${rec.bankName} (${rec.bankIfsc})", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                                StatusPill(
                                    text = st.label,
                                    color = when (st) {
                                        OnboardingStatus.APPROVED -> EmeraldSuccess
                                        OnboardingStatus.REJECTED -> CrimsonAlert
                                        else -> AmberWarning
                                    },
                                    background = when (st) {
                                        OnboardingStatus.APPROVED -> EmeraldSoft
                                        OnboardingStatus.REJECTED -> CrimsonSoft
                                        else -> AmberSoft
                                    }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            if (st == OnboardingStatus.APPROVED) {
                                val matchedEmp = employees.firstOrNull {
                                    it.employeeCode.equals(rec.employeeCode, ignoreCase = true) ||
                                        (rec.phone.isNotBlank() && it.phone == rec.phone && it.fullName.equals(rec.fullName, ignoreCase = true))
                                }
                                val hasLogin = matchedEmp?.loginPasswordHash?.isNotBlank() == true
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            IdCardGenerator.exportIdCardPdf(context, orgName, emergencyPhone, rec)
                                                .onFailure { onShowMessage("Failed to generate ID card: ${it.localizedMessage}") }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download / Share Employee ID Card PDF")
                                    }
                                    if (activeRole.canAddOrEdit) {
                                        Button(
                                            onClick = { credentialRecord = rec },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("onboarding_create_login_wa_${rec.employeeCode}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (hasLogin) "Reset Login & Send on WhatsApp" else "Create Login & Send on WhatsApp")
                                        }
                                    }
                                }
                            } else if (activeRole.role == UserRole.SUPER_ADMIN || activeRole.role == UserRole.MANAGER) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onUpdateStatus(rec, OnboardingStatus.APPROVED, activeRole.label, "Verified & approved") },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve & Issue ID")
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(rec, OnboardingStatus.REJECTED, activeRole.label, "Needs correction") },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Reject", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (activeRole.canAddOrEdit) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onDelete(rec.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    credentialRecord?.let { rec ->
        val matchedEmp = employees.firstOrNull {
            it.employeeCode.equals(rec.employeeCode, ignoreCase = true) ||
                (rec.phone.isNotBlank() && it.phone == rec.phone && it.fullName.equals(rec.fullName, ignoreCase = true))
        }
        CredentialEditorDialog(
            title = "Employee Login & WhatsApp",
            idLabel = "Employee ID",
            displayName = rec.fullName,
            subtitle = "${rec.designation} · ${rec.branchName}",
            initialLoginId = matchedEmp?.employeeCode?.ifBlank { rec.employeeCode } ?: rec.employeeCode,
            initialPhone = matchedEmp?.phone?.ifBlank { rec.phone } ?: rec.phone,
            initialEnabled = matchedEmp?.loginEnabled ?: true,
            hasExistingPassword = matchedEmp?.loginPasswordHash?.isNotBlank() == true,
            initialApkUrl = apkDownloadUrl,
            onGenerateId = { CredentialManagerUtil.generateEmployeeId(rec.fullName, employees.size + 1) },
            onDismiss = { credentialRecord = null },
            onSave = { newId, newPhone, rawPwd, pwdHash, enabled, sendWa, updatedApkUrl ->
                credentialRecord = null
                val finalApk = updatedApkUrl.ifBlank { apkDownloadUrl }
                if (matchedEmp != null) {
                    onUpdateEmployeeCredentials(matchedEmp, newId, newPhone, pwdHash, enabled, rawPwd)
                } else {
                    onCreateEmployee(
                        Employee(
                            employeeCode = newId,
                            fullName = rec.fullName,
                            departmentName = rec.departmentName,
                            designation = rec.designation,
                            phone = newPhone,
                            email = rec.email,
                            branchId = rec.branchId,
                            branchName = rec.branchName,
                            shiftName = "General",
                            active = true,
                            loginPasswordHash = pwdHash.orEmpty(),
                            loginEnabled = enabled,
                            passwordUpdatedAtMs = if (!pwdHash.isNullOrBlank()) System.currentTimeMillis() else 0L
                        ),
                        rawPwd
                    )
                }
                if (sendWa && !rawPwd.isNullOrBlank()) {
                    ExternalActions.sendEmployeeCredentialsViaWhatsApp(
                        context = context,
                        orgName = orgName,
                        employeeName = rec.fullName,
                        employeeId = newId,
                        rawPassword = rawPwd,
                        phone = newPhone,
                        branchName = rec.branchName,
                        designation = rec.designation,
                        apkDownloadUrl = finalApk
                    )
                }
            }
        )
    }
}
