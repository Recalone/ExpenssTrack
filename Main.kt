import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.io.File
@Serializable
data class Expensses(var category: String, var item: String, val price: Double, val isGrouped: Boolean, val date: String, val time : String)

fun wrapText(text: String, width: Int): List<String> {
    val words = text.split(", ")
    val lines = mutableListOf<String>()
    var current = ""
    for (word in words) {
        if ((current + word).length > width) {
            lines.add(current.trimEnd(',', ' '))
            current = "$word, "
        } else {
            current += "$word, "
        }
    }
    if (current.isNotBlank()) lines.add(current.trimEnd(',', ' '))
    return lines
}

fun printExpenses(expenses: MutableList<Expensses>) {
    println("%-15s %-20s %-10s %-10s %-12s %-8s"
        .format("Category", "Item", "Price", "Grouped", "Date", "Time"))
    println("-".repeat(75))

    val grouped = expenses.groupBy { it.category }

    for ((category, entries) in grouped) {
        var firstInCategory = true
        var total = 0.0

        for (e in entries) {
            val itemLines = wrapText(e.item, 20)
            total += e.price

            if (firstInCategory) {
                println("%-15s %-20s %-10.2f %-10s %-12s %-8s"
                    .format(category, itemLines[0], e.price, e.isGrouped, e.date, e.time))
                firstInCategory = false
            } else {
                println("%-15s %-20s %-10.2f %-10s %-12s %-8s"
                    .format("", itemLines[0], e.price, e.isGrouped, e.date, e.time))
            }

            for (i in 1 until itemLines.size) {
                println("%-15s %-20s".format("", itemLines[i]))
            }
        }

        // total row
        println("%-15s %-20s %-10s".format("", "─".repeat(20), "─".repeat(10)))
        println("%-15s %-20s %-10.2f".format("", "Total", total))
        println("%-15s %-20s %-10s".format("", "─".repeat(20), "─".repeat(10)))
        println()
    }
}

fun parseExpenses(holdWords: String, expenses: MutableList<Expensses>, isExistOrNot: MutableMap<String, String>): String? {

    var isGrouped = false
    var gflag = 0
    var category = "-"
    var item = "-"
    var price = -1.0
    if (holdWords.any { it.isDigit() }) {
            val result = Regex("@(\\w+)|#(\\w+)|\\d+\\.?\\d*")
                .findAll(holdWords)
                .map { it.value }
                .toList()
            var priceMoney = Regex("@\\w+|#\\w+|\\d+\\.?\\d*")
                .findAll(holdWords)
                .map {
                    when {
                        it.value.startsWith("@") -> "C"
                        it.value.startsWith("#") -> "I"
                        else -> "P"
                    }
                }
                .toList()
            val ptemp = priceMoney.count { it == "P" }
            val itemp = priceMoney.count { it == "I" }
            var temp = priceMoney.joinToString(separator = " ")
            priceMoney = temp.split("C").toMutableList()
            priceMoney = priceMoney.filter { it.isNotBlank() }.toMutableList()
            val cflag = result.count { it.startsWith("@") }
            val iflag = result.count { it.startsWith("#") }
            if (ptemp > itemp) {
                return if (itemp == 0)  "Invalid input — Price provided without item (CIP violation)"
                else "\t\t-----Invalid input — Price overwrite is not allowed-------\n"
            }
            if (priceMoney.size != cflag) {
                return "\t\t-----Please enter a price for each Category.------\n"
            } else {
                temp = priceMoney.joinToString(separator = "C")
                priceMoney = temp.split("I").toMutableList()
                priceMoney = priceMoney.filter { it.isNotBlank() }.toMutableList()
            }
            if (priceMoney.size != iflag) {
                println("---Please enter a price for each item. Otherwise, the total will be recorded as a grouped expense.---\n")
            }
            for (word in result) {
                if (word.startsWith("@")) {
                    category = word.substring(1)
                    price = -1.0
                } else if (word.startsWith("#")) {
                    isExistOrNot[word.substring(1)] = category
                    if (price == 0.0) {
                        item += ", " + word.substring(1)
                        isGrouped = true
                    } else {
                        if (gflag == 1) {
                            isGrouped = false
                            gflag = 0
                        }
                        item = word.substring(1)
                        price = 0.0
                    }
                } else {
                    price = word.toDouble()
                    gflag++
                }
                if (price != -1.0 && item == "-") {
                    return "Invalid format category [item can be group or single] (price) (Repeat) Example: @food #burger #pizza 90 @travel #ticket 500\n"
                } else if (price != -1.0 && price != 0.0) {
                    expenses.add(
                        Expensses(
                            category = category,
                            item = item.trim(',', ' '),
                            price = price,
                            isGrouped = isGrouped,
                            date = java.time.LocalDate.now().toString(),
                            time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                        )
                    )
                }
            }
        }else {
        return "\t\t-------Money paid is not mentioned!!!!-------\n"
    }
    return null
}

fun assignUnknown(updatedList: MutableList<String>, whatIsIt: Int) {

    val icount = updatedList.count { it.startsWith("#") }
    val pcount = updatedList.count { it.toDoubleOrNull() != null }
    if (icount < pcount) {
        for (i in updatedList.indices) {
            if (updatedList[i].toDoubleOrNull() != null) {
                var flag = -1
                for (j in i - 1 downTo 0) {
                    val prev = updatedList[j]
                    if (prev.startsWith("#")) {
                        flag = -1; break
                    } else if (prev.toDoubleOrNull() != null) {
                        break
                    }
                    if (!prev.startsWith("@") && prev.toDoubleOrNull() == null) {
                        flag = j
                    }
                }
                if (flag != -1) {
                    when (whatIsIt) {
                        1 -> updatedList[flag] = "#Unknown" + updatedList[flag]
                        3 -> updatedList[flag] = "@Unknown #Unknown " + updatedList[flag]
                    }
                }
            }
        }
    }
}

fun saveData(expenses: MutableList<Expensses>) {
    File("data.json").writeText(Json.encodeToString(expenses))
}

fun saveMemory(isExistOrNot: MutableMap<String, String>) {
    File("memory.json").writeText(Json.encodeToString(isExistOrNot))
}

fun loadData(): MutableList<Expensses> {
    val file = File("data.json")
    if (!file.exists()) return mutableListOf()
    return Json.decodeFromString(file.readText())
}

fun loadMemory(): MutableMap<String, String> {
    val file = File("memory.json")
    if (!file.exists()) return mutableMapOf()
    return Json.decodeFromString(file.readText())
}

fun main() {
    val isExistOrNot = loadMemory()  // ← change from mutableMapOf()
    val expenses = loadData()
    print(">> ")
    var holdWords = readln()
    while (holdWords.lowercase() != "quit") {
        val whatIsIt = when {
            holdWords.contains("#") && holdWords.contains("@") -> 0
            !holdWords.contains("#") && holdWords.contains("@") -> 1
            holdWords.contains("#") && !holdWords.contains("@") -> 2
            else -> 3
        }
        if (whatIsIt == 0) {
            val error = parseExpenses(holdWords, expenses, isExistOrNot)
            if (error != null) {
                println(error)
            }

        } else if (whatIsIt == 1) {
            val words = holdWords.split(" ")
            val updatedList = words.map { item ->
                if (isExistOrNot.containsKey(item)) "#$item"
                else item
            }.toMutableList()
            assignUnknown(updatedList,  whatIsIt)
            holdWords = updatedList.joinToString(" ")
            val error = parseExpenses(holdWords, expenses, isExistOrNot)
            if (error != null) {
                println(error)
            }
        }else if(whatIsIt == 2){
            val words = holdWords.split(" ")
            val updatedList = words.map { item ->
                if (item.startsWith("#")) "@Unknown $item"
                else item
            }.toMutableList()
            holdWords=updatedList.joinToString(" ")
            val error = parseExpenses(holdWords, expenses, isExistOrNot)
            if (error != null) {
                println(error)
            }
        }else{
            val words = holdWords.split(" ")
            var updatedList = words.map { item ->
                if (isExistOrNot.containsKey(item))
                    "@${isExistOrNot[item]} #$item"
                else
                    item
            }.toMutableList()
            holdWords = updatedList.joinToString(" ")
            updatedList = holdWords.split(" ").toMutableList()
            assignUnknown(updatedList, whatIsIt)
            holdWords = updatedList.joinToString(" ")
            val error = parseExpenses(holdWords, expenses, isExistOrNot)
            if (error != null) {
                println(error)
            }
        }

        print(">> ")
        holdWords = readln()
    }
    val isExistOrNotCategory = isExistOrNot.entries
        .groupBy({ it.value }, { it.key })
    objShow(isExistOrNot,isExistOrNotCategory,expenses)

    printExpenses(expenses)
    saveData(expenses)
    saveMemory(isExistOrNot)
}

fun objShow(isExistOrNot: MutableMap<String, String>, isExistOrNotCategory: Map<String, List<String>>, expenses: MutableList<Expensses>)
{
    for(key in isExistOrNotCategory.keys)
    {
        for(e in expenses)
        {
            if(e.category==key || e.category=="Unknown")
            {
                if(isExistOrNot[e.item] != e.category && !e.isGrouped) e.category = isExistOrNot[e.item].toString()

            }
        }
    }
}