package com.example.postopeprom.domain

data class Qor15Prompt(
    val number: Int,
    val text: String
)

object Qor15Prompts {
    val PART1 = listOf(
        Qor15Prompt(1, "편하게 숨을 쉴 수 있었습니까?"),
        Qor15Prompt(2, "음식을 잘 먹을 수 있었습니까?"),
        Qor15Prompt(3, "편하게 쉴 수 있었습니까?"),
        Qor15Prompt(4, "편하게 잠을 잘 수 있었습니까?"),
        Qor15Prompt(5, "도움없이 용변을 보고 개인위생에 신경쓸 수 있었습니까?"),
        Qor15Prompt(6, "가족이나 친구들과 평소와 같이 대화할 수 있었습니까?"),
        Qor15Prompt(7, "의사와 간호사로부터 도움을 받을 수 있었습니까?"),
        Qor15Prompt(8, "일상적인 집안일 또는 직장 일을 할 수 있었습니까?"),
        Qor15Prompt(9, "편안함을 느끼고 감정을 조절할 수 있었습니까?"),
        Qor15Prompt(10, "일반적으로 행복감을 느꼈습니까?")
    )

    val PART2 = listOf(
        Qor15Prompt(11, "중간 정도의 통증이 있었습니까?"),
        Qor15Prompt(12, "심한 통증이 있었습니까?"),
        Qor15Prompt(13, "구역이나 구토를 하였습니까?"),
        Qor15Prompt(14, "걱정되거나 불안했습니까?"),
        Qor15Prompt(15, "슬프거나 우울했습니까?")
    )

    val ALL = PART1 + PART2
}
