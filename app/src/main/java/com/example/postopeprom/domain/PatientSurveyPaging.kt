package com.example.postopeprom.domain

/** 환자 설문 한 화면에 두는 문항 수. 태블릿에서 스크롤 없이 고를 수 있게 맞춥니다. */
object PatientSurveyPaging {
    const val QOR_PER_PAGE = 3
    const val QOR_ITEM_COUNT = 15
    const val PART2_FIRST_NUMBER = 11
    const val PART2_FIRST_INDEX = PART2_FIRST_NUMBER - 1

    /**
     * 1부와 2부를 한 페이지에 섞지 않습니다.
     * 2부 첫 페이지는 안내 박스와 문항 2개를 둡니다.
     */
    private val QOR_PAGE_RANGES: List<IntRange> = listOf(
        0..2,
        3..5,
        6..8,
        9..9,
        10..11,
        12..14
    )

    fun qorPageCount(): Int = QOR_PAGE_RANGES.size

    fun qorPageIndex(itemIndex: Int): Int =
        QOR_PAGE_RANGES.indexOfFirst { itemIndex in it }.coerceAtLeast(0)

    fun qorItemIndices(pageIndex: Int): IntRange =
        QOR_PAGE_RANGES.getOrElse(pageIndex.coerceAtLeast(0)) { IntRange.EMPTY }

    fun qorPageTitle(pageIndex: Int): String {
        val range = qorItemIndices(pageIndex)
        if (range.isEmpty()) return ""
        val startNum = range.first + 1
        val endNum = range.last + 1
        val nums = if (startNum == endNum) "$startNum" else "$startNum–$endNum"
        return if (isPart2Page(pageIndex)) {
            "지난 24시간동안 발생한 증상 ($nums)"
        } else {
            "지난 24시간동안 느꼈던 감정 ($nums)"
        }
    }

    fun isPart2Page(pageIndex: Int): Boolean {
        val range = qorItemIndices(pageIndex)
        return !range.isEmpty() && range.first >= PART2_FIRST_INDEX
    }

    fun isPart2IntroPage(pageIndex: Int): Boolean {
        val range = qorItemIndices(pageIndex)
        return !range.isEmpty() && range.first == PART2_FIRST_INDEX
    }

    fun qorItemReverseScoring(itemIndex: Int): Boolean =
        itemIndex >= PART2_FIRST_INDEX
}
