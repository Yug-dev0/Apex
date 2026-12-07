package dev.apex.designsystem.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

/** Lint rules that keep feature code on Apex tokens and strings (design-system/android.md §1, AGENTS.md i18n). */
class ApexIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(
        ApexDetectors.RAW_COLOR,
        ApexDetectors.MATERIAL_COLOR_SCHEME,
        ApexDetectors.HARDCODED_TEXT,
    )
    override val api: Int = CURRENT_API
    override val minApi: Int = 12
    override val vendor: Vendor = Vendor(vendorName = "Apex", identifier = "dev.apex.designsystem")
}
