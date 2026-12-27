/*
 * Copyright (C) 2026 YAAP / OplusLtpo
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.ltpo.oplus.perapp

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.crdroid.ltpo.oplus.R
import java.util.Locale
import java.util.concurrent.Executors

class PerAppRefreshRateActivity : CollapsingToolbarBaseActivity() {

    private data class AppEntry(
        val packageName: String,
        val label: String,
        val icon: Drawable,
        val isLaunchable: Boolean,
        val isSystem: Boolean,
        var rateHz: Int?
    )

    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var searchEdit: EditText
    private lateinit var systemSwitch: Switch
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var emptyView: TextView
    private lateinit var adapter: AppAdapter

    private var supportedRates: List<Int> = emptyList()
    private var allEntries: List<AppEntry> = emptyList()
    private var showSystemApps: Boolean = false
    private var searchQuery: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_per_app_refresh_rate)
        setTitle(R.string.per_app_refresh_rate_title)

        supportedRates = PerAppRefreshRateStore.getSupportedRefreshRates(this)

        searchEdit = findViewById(R.id.search_edit)
        systemSwitch = findViewById(R.id.switch_show_system)
        recyclerView = findViewById(R.id.app_list)
        progressBar = findViewById(R.id.loading_progress)
        emptyView = findViewById(R.id.empty_view)

        adapter = AppAdapter { entry -> showRatePickerDialog(entry) }
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        searchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""
                applyFilterAndSort()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        systemSwitch.setOnCheckedChangeListener { _, isChecked ->
            showSystemApps = isChecked
            applyFilterAndSort()
        }

        loadApps()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.per_app_refresh_rate_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_reset_all -> {
                confirmResetAll()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun loadApps() {
        progressBar.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE
        emptyView.visibility = View.GONE

        executor.execute {
            val pm = packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launchablePkgs = pm.queryIntentActivities(launcherIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toHashSet()

            val rules = PerAppRefreshRateStore.getAllRules(this)
            val installed = pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            val entries = ArrayList<AppEntry>(installed.size)

            for (ai in installed) {
                val pkg = ai.packageName
                if (pkg == packageName) continue
                val isLaunchable = pkg in launchablePkgs
                val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = ai.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val icon = ai.loadIcon(pm)
                entries.add(
                    AppEntry(
                        packageName = pkg,
                        label = label,
                        icon = icon,
                        isLaunchable = isLaunchable,
                        isSystem = isSystem,
                        rateHz = rules[pkg]
                    )
                )
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                allEntries = entries
                progressBar.visibility = View.GONE
                applyFilterAndSort()
            }
        }
    }

    private fun applyFilterAndSort() {
        val filtered = allEntries.filter { entry ->
            val visibleByScope = showSystemApps || entry.isLaunchable || entry.rateHz != null
            if (!visibleByScope) return@filter false
            if (searchQuery.isEmpty()) return@filter true
            entry.label.lowercase(Locale.ROOT).contains(searchQuery) ||
                entry.packageName.lowercase(Locale.ROOT).contains(searchQuery)
        }.sortedWith(
            compareByDescending<AppEntry> { it.rateHz != null }
                .thenByDescending { it.isLaunchable }
                .thenBy { it.label.lowercase(Locale.ROOT) }
        )

        adapter.submitList(filtered)
        val isEmpty = filtered.isEmpty()
        recyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
        emptyView.visibility = if (isEmpty) View.VISIBLE else View.GONE
    }

    private fun showRatePickerDialog(entry: AppEntry) {
        val labels = ArrayList<String>(supportedRates.size + 1)
        val values = ArrayList<Int?>(supportedRates.size + 1)

        labels.add(getString(R.string.per_app_refresh_rate_default))
        values.add(null)
        for (hz in supportedRates) {
            labels.add(getString(R.string.per_app_refresh_rate_hz, hz))
            values.add(hz)
        }

        val checkedIndex = values.indexOf(entry.rateHz).let { if (it >= 0) it else 0 }

        AlertDialog.Builder(this)
            .setTitle(entry.label)
            .setSingleChoiceItems(labels.toTypedArray(), checkedIndex) { dialog, which ->
                val selectedHz = values[which]
                entry.rateHz = selectedHz
                PerAppRefreshRateStore.setRule(this, entry.packageName, selectedHz)
                PerAppRefreshRateManager.onRulesUpdated()
                applyFilterAndSort()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmResetAll() {
        AlertDialog.Builder(this)
            .setTitle(R.string.per_app_refresh_rate_reset_title)
            .setMessage(R.string.per_app_refresh_rate_reset_message)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                PerAppRefreshRateStore.clearAllRules(this)
                allEntries.forEach { it.rateHz = null }
                PerAppRefreshRateManager.onRulesUpdated()
                applyFilterAndSort()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private inner class AppAdapter(
        private val onClick: (AppEntry) -> Unit
    ) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

        private var items: List<AppEntry> = emptyList()

        fun submitList(newItems: List<AppEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_per_app_refresh_rate, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val iconView: ImageView = itemView.findViewById(R.id.app_icon)
            private val titleView: TextView = itemView.findViewById(R.id.app_name)
            private val pkgView: TextView = itemView.findViewById(R.id.app_package)
            private val rateView: TextView = itemView.findViewById(R.id.app_rate)

            fun bind(entry: AppEntry) {
                iconView.setImageDrawable(entry.icon)
                titleView.text = entry.label
                pkgView.text = entry.packageName
                rateView.text = if (entry.rateHz != null) {
                    getString(R.string.per_app_refresh_rate_hz, entry.rateHz)
                } else {
                    getString(R.string.per_app_refresh_rate_default)
                }
                rateView.alpha = if (entry.rateHz != null) 1.0f else 0.65f
                itemView.setOnClickListener { onClick(entry) }
            }
        }
    }
}
