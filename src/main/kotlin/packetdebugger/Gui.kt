package packetdebugger

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import java.util.Locale
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSplitPane
import javax.swing.JTabbedPane
import javax.swing.JTable
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.ListSelectionModel
import javax.swing.RowFilter
import javax.swing.SwingUtilities
import javax.swing.WindowConstants
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.table.AbstractTableModel
import javax.swing.table.TableRowSorter

class PacketDebuggerWindow {
    private val frame = JFrame("Packet Debugger")
    private val listenHost = JTextField(DEFAULT_LISTEN_HOST, 12)
    private val listenPort = JTextField(DEFAULT_LISTEN_PORT.toString(), 6)
    private val targetHost = JComboBox(arrayOf(DEFAULT_TARGET_HOST, "127.0.0.1")).apply { isEditable = true }
    private val targetPort = JTextField(DEFAULT_TARGET_PORT.toString(), 6)
    private val auxListenPort = JTextField(DEFAULT_AUX_LISTEN_PORT.toString(), 6)
    private val auxTargetPort = JTextField(DEFAULT_AUX_TARGET_PORT.toString(), 6)
    private val startButton = JButton("Start")
    private val stopButton = JButton("Stop")
    private val clearButton = JButton("Clear Stream")
    private val filterClearStream = JButton("Clear Stream")
    private val inbound = JCheckBox("Inbound", true)
    private val outbound = JCheckBox("Outbound", true)
    private val pingPackets = JCheckBox("Ping", false)
    private val categoryChecks = Category.entries.associateWith { JCheckBox(categoryLabel(it), true) }
    private val selectAllCategories = JButton("Select All")
    private val deselectAllCategories = JButton("Deselect All")
    private val opcodeFilter = JComboBox(opcodeFilterItems()).apply { isEditable = true }
    private val searchFilter = JTextField(18)
    private val model = PacketTableModel()
    private val sorter = TableRowSorter(model)
    private val table = JTable(model)
    private val tableScroll = JScrollPane(table)
    private val detail = JTextArea()
    private var proxy: PacketProxy? = null

    fun show() {
        frame.defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
        frame.layout = BorderLayout(8, 8)
        frame.minimumSize = Dimension(1040, 680)
        table.rowSorter = sorter
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        table.autoResizeMode = JTable.AUTO_RESIZE_LAST_COLUMN
        intArrayOf(92, 125, 65, 60, 185, 115, 360).forEachIndexed { index, width -> table.columnModel.getColumn(index).preferredWidth = width }
        table.selectionModel.addListSelectionListener { if (!it.valueIsAdjusting) showSelectedPacket() }
        detail.isEditable = false
        detail.lineWrap = true
        detail.wrapStyleWord = true
        detail.background = Color(250, 250, 250)
        stopButton.isEnabled = false
        startButton.addActionListener { startProxy() }
        stopButton.addActionListener { stopProxy() }
        clearButton.addActionListener { clearStream() }
        filterClearStream.addActionListener { clearStream() }
        inbound.addActionListener { applyFilters() }
        outbound.addActionListener { applyFilters() }
        pingPackets.addActionListener { applyFilters() }
        categoryChecks.values.forEach { box -> box.addActionListener { applyFilters() } }
        selectAllCategories.addActionListener { setCategorySelection(true) }
        deselectAllCategories.addActionListener { setCategorySelection(false) }
        (opcodeFilter.editor.editorComponent as JTextField).document.addDocumentListener(SimpleDocumentListener { applyFilters() })
        searchFilter.document.addDocumentListener(SimpleDocumentListener { applyFilters() })
        applyFilters()
        frame.add(buildControls(), BorderLayout.NORTH)
        frame.add(JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, JScrollPane(detail)).apply { resizeWeight = 0.68 }, BorderLayout.CENTER)
        frame.pack()
        frame.setLocationRelativeTo(null)
        frame.isVisible = true
    }

    private fun buildControls(): JTabbedPane {
        return JTabbedPane().apply {
            addTab("Connection", buildConnectionPanel())
            addTab("Filters", buildFilterPanel())
        }
    }

    private fun buildConnectionPanel(): JPanel {
        val panel = JPanel(GridBagLayout())
        fun add(component: java.awt.Component, x: Int, y: Int, w: Int = 1) {
            panel.add(component, GridBagConstraints().apply {
                gridx = x; gridy = y; gridwidth = w; insets = Insets(4, 5, 4, 5); anchor = GridBagConstraints.WEST
                fill = if (component is JTextField || component is JComboBox<*>) GridBagConstraints.HORIZONTAL else GridBagConstraints.NONE
                weightx = if (component is JTextField && w > 1) 1.0 else 0.0
            })
        }
        add(JLabel("Game listen"), 0, 0); add(listenHost, 1, 0); add(listenPort, 2, 0)
        add(JLabel("Target"), 3, 0); add(targetHost, 4, 0); add(targetPort, 5, 0)
        add(startButton, 6, 0); add(stopButton, 7, 0); add(clearButton, 8, 0)
        add(JLabel("JS5/WL"), 0, 1); add(auxListenPort, 1, 1); add(JLabel("to"), 2, 1); add(auxTargetPort, 3, 1)
        return panel
    }

    private fun buildFilterPanel(): JPanel {
        val panel = JPanel(GridBagLayout())
        fun add(component: java.awt.Component, x: Int, y: Int, w: Int = 1) {
            panel.add(component, GridBagConstraints().apply {
                gridx = x; gridy = y; gridwidth = w; insets = Insets(4, 5, 4, 5); anchor = GridBagConstraints.WEST
                fill = if (component is JTextField || component is JComboBox<*>) GridBagConstraints.HORIZONTAL else GridBagConstraints.NONE
                weightx = if (component is JTextField && w > 1) 1.0 else 0.0
            })
        }
        add(inbound, 0, 0); add(outbound, 1, 0); add(pingPackets, 2, 0)
        add(JLabel("Opcode"), 3, 0); add(opcodeFilter, 4, 0, 2)
        add(JLabel("Search"), 6, 0); add(searchFilter, 7, 0, 2)
        add(selectAllCategories, 0, 1); add(deselectAllCategories, 1, 1); add(filterClearStream, 2, 1)
        Category.entries.forEachIndexed { index, category ->
            val x = index % 6
            val y = 2 + index / 6
            add(categoryChecks.getValue(category), x, y)
        }
        return panel
    }

    private fun setCategorySelection(selected: Boolean) {
        categoryChecks.values.forEach { it.isSelected = selected }
        applyFilters()
    }

    private fun clearStream() {
        model.clear()
        detail.text = ""
    }

    private fun startProxy() {
        val target = (targetHost.editor.editorComponent as JTextField).text.trim()
        val options = ProxyOptions(listenHost.text.trim(), listenPort.text.trim().toInt(), target, targetPort.text.trim().toInt(), auxListenPort.text.trim().toInt(), auxTargetPort.text.trim().toInt())
        proxy = PacketProxy(options) { message -> SwingUtilities.invokeLater { addRow(systemRow(message)) } }.also {
            it.packetSink = { row -> SwingUtilities.invokeLater { addRow(row) } }
            it.start()
        }
        setRunning(true)
    }

    private fun addRow(row: PacketRow) {
        val bar = tableScroll.verticalScrollBar
        val atBottom = (bar.value + bar.visibleAmount) >= (bar.maximum - 24)
        model.add(row)
        if (atBottom) {
            SwingUtilities.invokeLater { bar.value = bar.maximum }
        }
    }

    private fun stopProxy() { proxy?.stop(); proxy = null; setRunning(false) }
    private fun setRunning(running: Boolean) {
        startButton.isEnabled = !running; stopButton.isEnabled = running
        listOf(listenHost, listenPort, targetHost, targetPort, auxListenPort, auxTargetPort).forEach { it.isEnabled = !running }
    }

    private fun showSelectedPacket() {
        val row = table.selectedRow
        if (row < 0) return
        val packet = model.get(sorter.convertRowIndexToModel(row))
        detail.text = buildString {
            appendLine("${packet.time} ${packet.direction.text}")
            appendLine("${packet.name} opcode=${packet.opcode} size=${packet.size} category=${categoryLabel(packet.category)}")
            val decoded = packet.decoded()
            if (decoded.isNotBlank()) {
                appendLine()
                appendLine(decoded)
            }
            val text = packet.text()
            if (text.isNotBlank()) {
                appendLine()
                appendLine("Text")
                appendLine(text)
            }
            val hex = packet.hex()
            if (hex.isNotBlank()) {
                appendLine()
                appendLine("Hex")
                appendLine(hex)
            }
        }
        detail.caretPosition = 0
    }

    private fun applyFilters() {
        val opcode = (opcodeFilter.editor.editorComponent as JTextField).text.trim()
        val search = searchFilter.text.trim().lowercase(Locale.ROOT)
        val selectedCategories = categoryChecks.filterValues { it.isSelected }.keys
        sorter.rowFilter = object : RowFilter<PacketTableModel, Int>() {
            override fun include(entry: Entry<out PacketTableModel, out Int>): Boolean {
                val row = model.get(entry.identifier)
                if (row.direction == Direction.INBOUND && !inbound.isSelected) return false
                if (row.direction == Direction.OUTBOUND && !outbound.isSelected) return false
                if (!pingPackets.isSelected && row.isPing()) return false
                if (opcode.isNotBlank() && opcode != "All") {
                    val selectedOpcode = opcode.substringBefore(" ").toIntOrNull()
                    if (selectedOpcode == null || row.opcode != selectedOpcode) return false
                }
                if (row.categories().none { it in selectedCategories }) return false
                if (search.isNotBlank()) {
                    val haystack = "${row.name} ${row.opcode} ${row.categoryText()} ${row.decoded()} ${row.text()} ${row.hex()}".lowercase(Locale.ROOT)
                    if (!haystack.contains(search)) return false
                }
                return true
            }
        }
    }
}

class PacketTableModel : AbstractTableModel() {
    private val rows = mutableListOf<PacketRow>()
    private val columns = arrayOf("Time", "Direction", "Opcode", "Size", "Packet", "Category", "Preview")
    fun add(row: PacketRow) { rows.add(row); fireTableRowsInserted(rows.lastIndex, rows.lastIndex) }
    fun clear() { val last = rows.lastIndex; rows.clear(); if (last >= 0) fireTableRowsDeleted(0, last) }
    fun get(row: Int): PacketRow = rows[row]
    override fun getRowCount(): Int = rows.size
    override fun getColumnCount(): Int = columns.size
    override fun getColumnName(column: Int): String = columns[column]
    override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
        val row = rows[rowIndex]
        return when (columnIndex) { 0 -> row.time; 1 -> row.direction.text; 2 -> row.opcode; 3 -> row.size; 4 -> row.name; 5 -> row.categoryText(); else -> row.preview() }
    }
}

class SimpleDocumentListener(private val action: () -> Unit) : DocumentListener {
    override fun insertUpdate(e: DocumentEvent) = action()
    override fun removeUpdate(e: DocumentEvent) = action()
    override fun changedUpdate(e: DocumentEvent) = action()
}














