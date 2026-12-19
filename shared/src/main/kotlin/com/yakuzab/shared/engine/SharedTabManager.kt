package com.yakuzab.shared.engine

import com.yakuzab.shared.model.BrowserTab
import com.yakuzab.shared.model.ClosedTabRecord
import com.yakuzab.shared.model.INTERNAL_HOME_URL

/**
 * Pure Kotlin tab manager enforcing:
 * - At least one tab always remains open
 * - Private tabs are never recorded in recently-closed restore history
 * - Reports when the last private tab is closed so the platform engine can wipe session data
 */
class SharedTabManager(
    initialTabs: List<BrowserTab> = listOf(BrowserTab(title = "Home")),
    private val maxClosedTabs: Int = 15,
) {
    private val openTabs = initialTabs.toMutableList()
    private val closedHistory = ArrayDeque<ClosedTabRecord>()
    var activeTabId: String = openTabs.first().id
        private set

    val tabs: List<BrowserTab>
        get() = openTabs.toList()

    val closedTabs: List<ClosedTabRecord>
        get() = closedHistory.toList()

    val hasPrivateTabs: Boolean
        get() = openTabs.any { it.isPrivate }

    fun activeTab(): BrowserTab =
        openTabs.firstOrNull { it.id == activeTabId } ?: openTabs.first()

    fun openNewTab(
        url: String = INTERNAL_HOME_URL,
        isPrivate: Boolean = false,
        switchTo: Boolean = true,
    ): BrowserTab {
        val tab = BrowserTab(
            url = url,
            title = if (url == INTERNAL_HOME_URL) (if (isPrivate) "Private Tab" else "New Tab") else url,
            isPrivate = isPrivate,
        )
        openTabs.add(tab)
        if (switchTo) activeTabId = tab.id
        return tab
    }

    fun selectTab(tabId: String): BrowserTab? {
        val target = openTabs.firstOrNull { it.id == tabId } ?: return null
        activeTabId = target.id
        return target
    }

    fun updateTab(tabId: String, updater: (BrowserTab) -> BrowserTab): BrowserTab? {
        val idx = openTabs.indexOfFirst { it.id == tabId }
        if (idx == -1) return null
        val updated = updater(openTabs[idx])
        openTabs[idx] = updated
        return updated
    }

    data class CloseResult(
        val closedTab: BrowserTab?,
        val closedLastPrivateTab: Boolean,
        val activeTab: BrowserTab,
    )

    fun closeTab(tabId: String): CloseResult {
        val idx = openTabs.indexOfFirst { it.id == tabId }
        if (idx == -1) {
            return CloseResult(null, false, activeTab())
        }
        val target = openTabs.removeAt(idx)
        val hadPrivateBefore = target.isPrivate || openTabs.any { it.isPrivate }
        if (!target.isPrivate && target.url != INTERNAL_HOME_URL) {
            closedHistory.addFirst(ClosedTabRecord(url = target.url, title = target.title))
            while (closedHistory.size > maxClosedTabs) {
                closedHistory.removeLast()
            }
        }
        if (openTabs.isEmpty()) {
            val fresh = BrowserTab(title = "Home", isPrivate = false)
            openTabs.add(fresh)
            activeTabId = fresh.id
        } else if (activeTabId == tabId) {
            activeTabId = openTabs.last().id
        }
        val closedLastPrivate = hadPrivateBefore && target.isPrivate && openTabs.none { it.isPrivate }
        return CloseResult(target, closedLastPrivate, activeTab())
    }

    fun closeAllTabs(privateOnly: Boolean): Boolean {
        val toClose = openTabs.filter { if (privateOnly) it.isPrivate else true }
        val hadPrivate = openTabs.any { it.isPrivate }
        toClose.forEach { tab ->
            if (!tab.isPrivate && tab.url != INTERNAL_HOME_URL) {
                closedHistory.addFirst(ClosedTabRecord(url = tab.url, title = tab.title))
                while (closedHistory.size > maxClosedTabs) {
                    closedHistory.removeLast()
                }
            }
        }
        openTabs.removeAll { if (privateOnly) it.isPrivate else true }
        if (openTabs.isEmpty()) {
            val fresh = BrowserTab(title = "Home", isPrivate = false)
            openTabs.add(fresh)
            activeTabId = fresh.id
        } else if (openTabs.none { it.id == activeTabId }) {
            activeTabId = openTabs.last().id
        }
        return hadPrivate && openTabs.none { it.isPrivate }
    }

    fun restoreLastClosedTab(): BrowserTab? {
        val record = closedHistory.removeFirstOrNull() ?: return null
        return openNewTab(url = record.url, isPrivate = false, switchTo = true)
    }

    fun shouldRecordHistory(tab: BrowserTab, excludePrivateFromHistory: Boolean): Boolean {
        if (tab.url == INTERNAL_HOME_URL) return false
        return !(tab.isPrivate && excludePrivateFromHistory)
    }
}
