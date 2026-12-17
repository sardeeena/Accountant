package com.example.feature.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.LedgerCard
import com.example.core.design.SectionHeader
import com.example.core.design.StatusBadge

private data class OfficeModuleSpec(
    val id: String,
    val title: String,
    val milestone: String,
    val statusBadge: String,
    val tone: BadgeTone,
    val summary: String,
    val icon: ImageVector,
    val deliverables: List<String>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModulesHubScreen(modifier: Modifier = Modifier) {
    val modules = remember {
        listOf(
            OfficeModuleSpec(
                id = "m2_companies",
                title = "Multi-Company Management",
                milestone = "Milestone M2",
                statusBadge = "Active (M2)",
                tone = BadgeTone.Success,
                summary = "Create isolated Egyptian client workspaces, configure fiscal years, TRN/CR details, and switch contexts.",
                icon = Icons.Outlined.Business,
                deliverables = listOf(
                    "Company CRUD & workspace switcher",
                    "Egyptian tax profile & accounting period locks",
                    "Strict cross-company data isolation tests",
                ),
            ),
            OfficeModuleSpec(
                id = "m3_accounting",
                title = "Double-Entry Accounting Engine",
                milestone = "Milestone M3",
                statusBadge = "Active (M3)",
                tone = BadgeTone.Success,
                summary = "Per-company Chart of Accounts, balanced journals, general ledger, trial balance, reversals, and period closing.",
                icon = Icons.Outlined.Book,
                deliverables = listOf(
                    "Mandatory debits == credits validation & atomic posting",
                    "Immutable posted entries with traceable reversals",
                    "General Ledger, Trial Balance & period close controls",
                ),
            ),
            OfficeModuleSpec(
                id = "m4_invoicing_banking",
                title = "Invoicing, Expenses & Banking",
                milestone = "Milestone M4",
                statusBadge = "Planned M4",
                tone = BadgeTone.Neutral,
                summary = "Customers, suppliers, tax/simplified invoices, payment tracking, bank accounts, and statement reconciliation.",
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                deliverables = listOf(
                    "Sales invoices, credit/debit notes & partial payments",
                    "Purchase bills, expense categorization & attachments",
                    "Bank transfers & unmatched transaction detection",
                ),
            ),
            OfficeModuleSpec(
                id = "m5_excel_office",
                title = "Excel & Office Center",
                milestone = "Milestone M5",
                statusBadge = "Planned M5",
                tone = BadgeTone.Neutral,
                summary = "10-step transactional XLSX/CSV import workflow and formatted workbook/PDF financial exports.",
                icon = Icons.Outlined.TableChart,
                deliverables = listOf(
                    "Worksheet preview, column mapping & duplicate detection",
                    "Transactional batch import with approval gate",
                    "Formula-structured Excel financial schedules",
                ),
            ),
            OfficeModuleSpec(
                id = "m6_egyptian_tax",
                title = "Egyptian Tax & ETA Architecture",
                milestone = "Milestone M6",
                statusBadge = "Planned M6",
                tone = BadgeTone.Neutral,
                summary = "Version-controlled Egyptian VAT, corporate/payroll/withholding tax rules and ETA e-Invoicing integration layer.",
                icon = Icons.Outlined.Gavel,
                deliverables = listOf(
                    "Rules sourced from ETA, MOF, and FRA with legal citations",
                    "UNVERIFIED flagging for unconfirmed regulations",
                    "ETA validation, UUID tracking & submission status model",
                ),
            ),
            OfficeModuleSpec(
                id = "m7_ai_suite",
                title = "AI Accounting Assistants",
                milestone = "Milestone M7",
                statusBadge = "Planned M7",
                tone = BadgeTone.Neutral,
                summary = "Gemini-powered draft journal suggestions, OCR extraction, and audit explanations with mandatory owner approval.",
                icon = Icons.Outlined.AutoAwesome,
                deliverables = listOf(
                    "Deterministic math stays in accounting engine, never AI",
                    "Company-isolated context and explicit approval gate",
                    "Server-side protected Gemini integration",
                ),
            ),
            OfficeModuleSpec(
                id = "m8_automation",
                title = "Automation Engine",
                milestone = "Milestone M8",
                statusBadge = "Planned M8",
                tone = BadgeTone.Neutral,
                summary = "WorkManager background jobs for overdue reminders, recurring drafts, tax deadline alerts, and backups.",
                icon = Icons.Outlined.Schedule,
                deliverables = listOf(
                    "Idempotent triggers with execution history & retry controls",
                    "Month-end and tax-deadline checklists",
                ),
            ),
            OfficeModuleSpec(
                id = "m9_reporting",
                title = "Financial Reporting Suite",
                milestone = "Milestone M9",
                statusBadge = "Planned M9",
                tone = BadgeTone.Neutral,
                summary = "Trial Balance, Balance Sheet, Income Statement, Cash Flow, VAT & Depreciation schedules reconciled to ledger.",
                icon = Icons.Outlined.Assessment,
                deliverables = listOf(
                    "Drill-down from statement lines to posted journal entries",
                    "Excel and PDF exports per isolated company",
                ),
            ),
        )
    }

    var selectedModule by remember { mutableStateOf<OfficeModuleSpec?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("modules_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Office Modules Roadmap",
                subtitle = "M1–M3 are active; tap any module to inspect its deliverables",
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        items(modules, key = { it.id }) { module ->
            LedgerCard(
                onClick = { selectedModule = module },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("module_card_${module.id}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = module.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = module.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(text = module.statusBadge, tone = module.tone)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = module.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                }
            }
        }
    }

    selectedModule?.let { spec ->
        ModalBottomSheet(
            onDismissRequest = { selectedModule = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusBadge(text = spec.milestone, tone = spec.tone)
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = spec.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccountantTheme.colors.textSecondary,
                )
                HorizontalDivider(color = AccountantTheme.colors.border)
                Text(
                    text = "Planned Deliverables",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                spec.deliverables.forEach { line ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
