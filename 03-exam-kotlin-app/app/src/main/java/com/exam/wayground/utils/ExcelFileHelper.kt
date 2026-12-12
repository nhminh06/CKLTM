package com.exam.wayground.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File

object ExcelFileHelper {

    private const val MIME_XLSX =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun showSavedFileDialog(context: Context, title: String, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setMessage("Đã lưu file: ${file.name}\n\nBạn có thể mở trực tiếp hoặc chia sẻ/lưu sang ứng dụng khác.")
            .setPositiveButton("Mở file") { _, _ ->
                val openIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, MIME_XLSX)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                try {
                    context.startActivity(Intent.createChooser(openIntent, "Mở file Excel"))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(
                        context,
                        "Thiết bị chưa có ứng dụng đọc file Excel. Hãy dùng nút Chia sẻ.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNeutralButton("Chia sẻ / Lưu vào…") { _, _ ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = MIME_XLSX
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, file.name)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ hoặc lưu file"))
            }
            .setNegativeButton("Đóng", null)
            .show()
    }
}
