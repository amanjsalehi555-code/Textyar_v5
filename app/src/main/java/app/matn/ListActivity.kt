package app.matn

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import java.text.SimpleDateFormat
import java.util.*

class ListActivity : ComponentActivity() {

    private lateinit var key: String
    private var isNotes = true
    private var items = mutableListOf<Item>()
    private var filtered = mutableListOf<Pair<Int, Item>>()
    private val selected = mutableSetOf<Int>()
    private lateinit var listContainer: LinearLayout
    private lateinit var search: EditText
    private lateinit var emptyView: TextView
    private lateinit var selectionBar: LinearLayout
    private val dateFmt = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale("fa"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        key = intent.getStringExtra("key") ?: "notes"
        isNotes = key == "notes"

        val bg = Theme.bg(this)
        val textCol = Theme.text(this)
        val muted = Theme.muted(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Scene(Theme.gold)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Top bar
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(12), dp(12), dp(8))
        }
        top.addView(TextView(this).apply {
            text = "→"
            textSize = 22f
            setTextColor(Theme.PRIMARY)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { finish() }
            press()
        })
        top.addView(TextView(this).apply {
            text = if (isNotes) "یادداشت‌ها" else if (key == "trash") "سطل بازیافت" else "تاریخچه"
            textSize = 20f
            setTextColor(textCol)
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        if (isNotes) {
            top.addView(TextView(this).apply {
                text = "＋"
                textSize = 24f
                setTextColor(Theme.PRIMARY)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setOnClickListener { editNote(-1) }
                press()
            })
        }
        root.addView(top)

        // Search
        search = EditText(this).apply {
            hint = "جست‌وجو…"
            setTextColor(textCol)
            setHintTextColor(muted)
            textSize = 15f
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = cardBg(14)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { applyFilter() }
            })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16), dp(4), dp(16), dp(8))
        })

        if (isNotes) root.button("فیلتر بر اساس دسته", Theme.PRIMARY) {
            val cats = listOf("همه") + items.map { it.cat }.filter { it.isNotBlank() }.distinct()
            AlertDialog.Builder(this).setItems(cats.toTypedArray()) { _, i ->
                search.setText(if (i == 0) "" else cats[i])
            }.show()
        }

        // Multi-select action bar
        selectionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            visibility = View.GONE
            background = round(12, Theme.card(this@ListActivity))
        }
        fun actBtn(label: String, color: Int, action: () -> Unit) {
            selectionBar.addView(TextView(this).apply {
                text = label
                setTextColor(color)
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { action() }
                press()
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        actBtn("حذف انتخاب‌شده", Theme.DANGER) { deleteSelected() }
        actBtn("لغو", muted) {
            selected.clear()
            refreshList()
        }
        root.addView(selectionBar, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16), 0, dp(16), dp(6))
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(24))
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        emptyView = TextView(this).apply {
            text = if (isNotes) "یادداشتی وجود ندارد\nبرای افزودن روی ＋ بزنید" else "تاریخچه‌ای وجود ندارد"
            setTextColor(muted)
            gravity = Gravity.CENTER
            textSize = 14.5f
            setPadding(0, dp(56), 0, 0)
            visibility = View.GONE
        }
        root.addView(emptyView)

        setContentView(root)
        load()
        if (Prefs.flag(this, "lock", false)) {
            root.visibility = View.INVISIBLE
            unlock({ root.visibility = View.VISIBLE }, { finish() })
        }
    }

    private fun load() {
        items = Store.list(this, key)
        applyFilter()
    }

    private fun applyFilter() {
        val q = search.text.toString().trim().norm()
        filtered = items.mapIndexed { i, it -> i to it }
            .filter { (_, it) ->
                q.isEmpty() || it.title.norm().contains(q) || it.body.norm().contains(q) || it.cat.norm().contains(q)
            }.sortedByDescending { it.second.fav }.toMutableList()
        refreshList()
    }

    private fun refreshList() {
        listContainer.removeAllViews()
        selectionBar.visibility = if (selected.isNotEmpty()) View.VISIBLE else View.GONE
        emptyView.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE

        val textCol = Theme.text(this)
        val muted = Theme.muted(this)

        filtered.forEach { (origIdx, item) ->
            val isSel = selected.contains(origIdx)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = if (isSel)
                    roundStroke(16, if (Theme.isDark(this@ListActivity)) Color.parseColor("#0C2A3A") else Theme.PRIMARY_SOFT, Theme.PRIMARY, 2)
                else
                    cardBg(16)
                setOnClickListener {
                    if (selected.isNotEmpty()) toggleSelect(origIdx)
                    else openItem(origIdx)
                }
                setOnLongClickListener {
                    toggleSelect(origIdx)
                    true
                }
            }

            card.addView(TextView(this).apply {
                text = (if (item.fav) "⭐ " else "") + (if (item.cat.isNotBlank()) "[${item.cat}] " else "") + item.title.ifBlank { item.body.take(40).replace("\n", " ") }
                    .let { if (it.length > 42) it.take(40) + "…" else it }
                textSize = 15f
                setTextColor(textCol)
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
            })

            if (item.body.isNotBlank() && item.title.isNotBlank()) {
                card.addView(TextView(this).apply {
                    text = item.body.take(80).replace("\n", " ")
                    textSize = 13f
                    setTextColor(muted)
                    maxLines = 2
                    setPadding(0, dp(4), 0, 0)
                })
            }

            if (item.time > 0) {
                card.addView(TextView(this).apply {
                    text = dateFmt.format(Date(item.time))
                    textSize = 11.5f
                    setTextColor(muted)
                    setPadding(0, dp(6), 0, 0)
                })
            }

            listContainer.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, dp(5), 0, dp(5))
            })
        }
    }

    private fun toggleSelect(idx: Int) {
        if (selected.contains(idx)) selected.remove(idx) else selected.add(idx)
        refreshList()
        vibrate(18)
    }

    private fun deleteSelected() {
        if (selected.isEmpty()) return
        AlertDialog.Builder(this)
            .setMessage("${selected.size} مورد حذف شود؟")
            .setPositiveButton("حذف") { _, _ ->
                Store.removeAt(this, key, selected)
                selected.clear()
                load()
                toast("حذف شد")
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun openItem(idx: Int) {
        if (key == "trash") {
            AlertDialog.Builder(this).setMessage(items[idx].body.take(500))
                .setPositiveButton("بازیابی به یادداشت‌ها") { _, _ ->
                    Store.save(this, "notes", listOf(items[idx]) + Store.list(this, "notes"))
                    Store.removeAt(this, "trash", listOf(idx)); load()
                }
                .setNegativeButton("بستن", null).show()
        } else if (isNotes) {
            editNote(idx)
        } else {
            val item = items[idx]
            val edit = EditText(this).apply {
                setText(item.body)
                setTextColor(Theme.text(this@ListActivity))
                setTextIsSelectable(true)
                minLines = 6
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = cardBg(12)
            }
            AlertDialog.Builder(this)
                .setTitle("تاریخچه")
                .setView(ScrollView(this).apply { addView(edit) })
                .setPositiveButton("کپی") { _, _ -> copy(edit.text.toString()) }
                .setNeutralButton("حذف") { _, _ ->
                    Store.removeAt(this, key, listOf(idx))
                    load()
                    toast("حذف شد")
                }
                .setNegativeButton("بستن", null)
                .show()
        }
    }

    private fun editNote(index: Int) {
        val list = Store.list(this, "notes")
        val textCol = Theme.text(this)
        val muted = Theme.muted(this)

        val titleIn = EditText(this).apply {
            hint = "عنوان"
            setText(if (index >= 0) list[index].title else "")
            setTextColor(textCol)
            setHintTextColor(muted)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = cardBg(12)
        }
        val bodyIn = EditText(this).apply {
            hint = "متن یادداشت"
            minLines = 6
            setText(if (index >= 0) list[index].body else "")
            setTextColor(textCol)
            setHintTextColor(muted)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = cardBg(12)
        }
        val catIn = EditText(this).apply {
            hint = "دسته (مثلاً کار، درس)"
            setText(if (index >= 0) list[index].cat else "")
            setTextColor(textCol); setHintTextColor(muted)
            setPadding(dp(14), dp(12), dp(14), dp(12)); background = cardBg(12)
        }
        val box = column(8).apply {
            addView(catIn)
            addView(titleIn)
            addView(View(this@ListActivity), LinearLayout.LayoutParams(-1, dp(8)))
            addView(bodyIn)
            if (index >= 0) button("📋 کپی") { copy(bodyIn.text.toString()) }
            if (index >= 0) button(if (list[index].fav) "برداشتن سنجاق" else "⭐ سنجاق کردن") {
                list[index] = list[index].copy(fav = !list[index].fav)
                Store.save(this@ListActivity, "notes", list); load(); toast("انجام شد؛ پنجره را ببندید")
            }
        }
        val d = AlertDialog.Builder(this)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("ذخیره") { _, _ ->
                val item = Item(titleIn.text.toString().trim(), bodyIn.text.toString().trim(), cat = catIn.text.toString().trim())
                if (item.body.isBlank()) {
                    toast("متن خالی است")
                    return@setPositiveButton
                }
                if (index >= 0) list[index] = item.copy(fav = list[index].fav) else list.add(0, item)
                Store.save(this, "notes", list)
                toast("ذخیره شد")
                load()
            }
            .setNegativeButton("انصراف", null)
        if (index >= 0) {
            d.setNeutralButton("حذف") { _, _ ->
                Store.removeAt(this, "notes", listOf(index))
                toast("حذف شد")
                load()
            }
        }
        d.show()
    }
}

private fun String.norm() = lowercase().replace('ي', 'ی').replace('ك', 'ک')
