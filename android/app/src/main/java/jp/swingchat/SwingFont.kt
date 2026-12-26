package jp.swingchat

/** Nine horizontal slices per letter. Octal masks for 3 dots, base 32 for 5.
 * The most significant bit is the left edge. Expand to 32 rows with soft edges.
 */
internal object SwingFont {
    private const val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 "
    private val narrow = listOf(
        "255557555", "655565556", "344444443", "655555556", "744464447", // A-E
        "744464444", "344475553", "555575555", "722222227", "111111552",
        "555646555", "444444447", "577755555", "555775555", "255555552",
        "655564444", "255555573", "655566555", "344421116", "722222222",
        "555555552", "555555522", "555557775", "555222555", "555522222",
        "711122447", "755575557", "262222227", "611124447", "611131116",
        "555571111", "744461116", "344465552", "711122222", "255525552",
        "255531116", "000000000"
    )
    private val wide = listOf(
        "4ahhhvhhh", "uhhhuhhhu", "fgggggggf", "uhhhhhhhu", "vgggugggv",
        "vgggugggg", "fgggnhhhf", "hhhhvhhhh", "e4444444e", "7111111he",
        "hiikokiih", "ggggggggv", "hrlllhhhh", "hhppljjhh", "ehhhhhhhe",
        "uhhhugggg", "ehhhhhlib", "uhhhukihh", "fggge111u", "v44444444",
        "hhhhhhhhe", "hhhhhhaa4", "hhhhlllrh", "hhaa4aahh", "hhha44444",
        "v112448gv", "ehhjlphhe", "4c444444e", "eh1248ggv", "u111e111u",
        "26aiiv222", "vgggu111u", "eggguhhhe", "v11224444", "ehhhehhhe",
        "ehhhf111e", "000000000"
    )

    fun supports(text: String) = text.isNotBlank() && text.all { it in alphabet }

    fun render(text: String, columns: Int): Array<IntArray> {
        require(supports(text) && columns >= text.length)
        val grid = Array(columns) { IntArray(32) }
        for ((i, ch) in text.withIndex()) {
            val start = i*columns/text.length
            val cell = (i+1)*columns/text.length - start
            val width = cell - if (cell >= 4) maxOf(1,cell/6) else 0
            val dots = if (width >= 5) 5 else 3
            val pattern = (if (dots == 5) wide else narrow)[alphabet.indexOf(ch)]
            // Integrate exact horizontal overlap so a 4-column cell keeps a dark separator.
            for (x in 0 until width) for (y in 0 until 32) {
                var sum = 0
                for (k in 0..3) {
                    val mask = pattern[(4*y+k)*9/128].digitToInt(32)
                    for (bit in 0 until dots) {
                        if ((mask and (1 shl (dots-1-bit))) == 0) continue
                        val overlap = minOf((x+1)*dots,(bit+1)*width) - maxOf(x*dots,bit*width)
                        sum += maxOf(0,overlap)
                    }
                }
                grid[start+x][y] = sum*255/(dots*4)
            }
        }
        return grid
    }
}
