package com.hpp.daftree.models;

import static com.hpp.daftree.helpers.LanguageHelper.isRTL;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import com.hpp.daftree.R;
import com.hpp.daftree.database.User;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Image;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfPageEventHelper;
import com.itextpdf.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ReportHeaderFooter extends PdfPageEventHelper {
    private final Context context;
    private final User userProfile;
    private final Locale currentLocale;
    private final boolean isRTL;
    private final Font headerFont, footerFont, smallHeaderFont;
    private Image profileImage;

    public ReportHeaderFooter(Context context, User userProfile, Locale locale, boolean isRTL) {
        this.context = context;
        this.userProfile = userProfile;
        this.currentLocale = locale;
        this.isRTL = isRTL(context);

        try {
            BaseFont bf;
            if (isRTL) {
                bf = BaseFont.createFont("assets/Cairo.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            } else {
//                bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.EMBEDDED);
                bf = BaseFont.createFont("assets/Cairo.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);

            }

            this.headerFont = new Font(bf, 10, Font.UNDERLINE | Font.NORMAL, BaseColor.DARK_GRAY);
            this.footerFont = new Font(bf, 8, Font.ITALIC, BaseColor.GRAY);
            this.smallHeaderFont = new Font(bf, 9, Font.NORMAL, BaseColor.DARK_GRAY);

            if (userProfile != null && userProfile.getProfileImageUri() != null) {
                try {
                    Bitmap bmp = BitmapFactory.decodeFile(userProfile.getProfileImageUri());
                    ByteArrayOutputStream stream = new ByteArrayOutputStream();
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, stream);
                    this.profileImage = Image.getInstance(stream.toByteArray());
                    this.profileImage.scaleToFit(60, 60);
                } catch (Exception e) {
                    this.profileImage = null;
                    Log.e("HeaderFooter", "Failed to load profile image", e);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to create fonts for header/footer", e);
        }
    }

    private String getString(int resId) {
        return context.getString(resId);
    }

    @Override
    public void onStartPage(PdfWriter writer, Document document) {
        try {
            if (userProfile == null || userProfile.getName() == null) {
                return;
            }

            PdfPTable headerTable = new PdfPTable(3);
            headerTable.setWidthPercentage(100);
            headerTable.setRunDirection(isRTL ? PdfWriter.RUN_DIRECTION_RTL : PdfWriter.RUN_DIRECTION_LTR);
            headerTable.setWidths(new float[]{3, 2, 3});

            // بيانات المستخدم
            Phrase userPhrase = new Phrase();
            if (userProfile.getName() != null)
                userPhrase.add(new Phrase(userProfile.getName() + "\n\n", headerFont));
            if (userProfile.getAddress() != null)
                userPhrase.add(new Phrase(userProfile.getAddress() + "\n\n", smallHeaderFont));
            if (userProfile.getPhone() != null)
                userPhrase.add(new Phrase(userProfile.getPhone(), smallHeaderFont));

            PdfPCell userCell = new PdfPCell(userPhrase);
            userCell.setHorizontalAlignment(isRTL ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            userCell.setVerticalAlignment(Element.ALIGN_TOP);
            userCell.setBorder(Rectangle.NO_BORDER);
            userCell.setPadding(5);

            // الصورة
            PdfPCell logoCell = (profileImage != null) ? new PdfPCell(profileImage) : new PdfPCell();
            logoCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            logoCell.setBorder(Rectangle.NO_BORDER);

            // اسم الشركة
            PdfPCell companyCell = new PdfPCell(new Phrase(
            userProfile.getCompany() != null ? userProfile.getCompany() : "", headerFont));
            companyCell.setHorizontalAlignment(isRTL ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            companyCell.setVerticalAlignment(Element.ALIGN_TOP);
            companyCell.setBorder(Rectangle.NO_BORDER);
            companyCell.setPadding(5);

            // إضافة الخلايا حسب اتجاه اللغة
            if (isRTL) {
                headerTable.addCell(companyCell);
                headerTable.addCell(logoCell);
                headerTable.addCell(userCell);
            } else {
                headerTable.addCell(userCell);
                headerTable.addCell(logoCell);
                headerTable.addCell(companyCell);
            }

            headerTable.setTotalWidth(document.right() - document.left());
            headerTable.writeSelectedRows(0, -1, document.leftMargin(),
                    document.top() + 80, writer.getDirectContent());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
        try {
            // إنشاء جدول الفوتر المكون من خليتين
            PdfPTable footerTable = new PdfPTable(2);
            footerTable.setWidthPercentage(100);
            footerTable.setRunDirection(isRTL ? PdfWriter.RUN_DIRECTION_RTL : PdfWriter.RUN_DIRECTION_LTR);
            footerTable.setWidths(new float[]{1, 1}); // تقسيم متساوي للخليتين

            // نص إنشاء المستند (الخلية اليمنى)
            String createdByText = isRTL ?
                    "تم انشاء هذا المستند بواسطة تطبيق دفتر اليوميات" :
                    "This document was created by Expense Tracker App";

            PdfPCell createdByCell = new PdfPCell(new Phrase(createdByText, footerFont));
            createdByCell.setHorizontalAlignment(!isRTL ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            createdByCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            createdByCell.setBorder(Rectangle.NO_BORDER);
            createdByCell.setPadding(5);

            // تاريخ الطباعة ورقم الصفحة (الخلية اليسرى)
            @SuppressLint("DefaultLocale") String pageInfoText = String.format(isRTL ?
                            "صفحة %d | تاريخ الطباعة: %s" :
                            "Page %d | Print Date: %s",
                    writer.getPageNumber(),
                    new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()));

            PdfPCell pageInfoCell = new PdfPCell(new Phrase(pageInfoText, footerFont));
            pageInfoCell.setHorizontalAlignment(!isRTL ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            pageInfoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            pageInfoCell.setBorder(Rectangle.NO_BORDER);
            pageInfoCell.setPadding(5);

            // إضافة الخلايا حسب اتجاه اللغة
            if (isRTL) {
                // للغات RTL: اليمين أولاً ثم اليسار
                footerTable.addCell(createdByCell);
                footerTable.addCell(pageInfoCell);
            } else {
                // للغات LTR: اليسار أولاً ثم اليمين
                footerTable.addCell(pageInfoCell);
                footerTable.addCell(createdByCell);
            }

            // وضع الجدول في أسفل الصفحة
            footerTable.setTotalWidth(document.right() - document.left());
            footerTable.writeSelectedRows(0, -1,
                    document.leftMargin(),
                    document.bottom() - 20, // ارتفاع من أسفل الصفحة
                    writer.getDirectContent());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}