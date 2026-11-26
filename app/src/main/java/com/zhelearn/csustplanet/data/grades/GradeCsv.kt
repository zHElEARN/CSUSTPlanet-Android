package com.zhelearn.csustplanet.data.grades

import java.io.Writer

private const val GradeCsvHeader =
    "开课学期,课程编号,课程名称,分组名,成绩,详细成绩链接,修读方式,成绩标识,学分,总学时,绩点,补重学期,考核方式,考试性质,课程属性,课程性质,课程类别"

internal fun Writer.writeGradesCsv(grades: List<GradeRecord>) {
    write(GradeCsvHeader)
    write("\r\n")
    for (grade in grades) {
        val detail = grade.detailSource
        val fields = listOf(
            grade.semester,
            grade.courseId,
            grade.courseName,
            grade.groupName,
            grade.grade.toString(),
            detail.url,
            detail.studyMode,
            detail.gradeIdentifier,
            grade.credit.toString(),
            detail.totalHours.toString(),
            grade.gradePoint.toString(),
            detail.retakeSemester,
            detail.assessmentMethod,
            detail.examNature,
            grade.courseAttribute,
            detail.courseNature,
            detail.courseCategory,
        )
        write(fields.joinToString(",") { it.escapeCsvField() })
        write("\r\n")
    }
}

private fun String.escapeCsvField(): String =
    if (any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
        "\"${replace("\"", "\"\"")}\""
    } else {
        this
    }
