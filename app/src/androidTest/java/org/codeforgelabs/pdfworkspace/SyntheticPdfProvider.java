package org.codeforgelabs.pdfworkspace;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

public final class SyntheticPdfProvider extends ContentProvider {
    public static final String AUTHORITY = "org.codeforgelabs.pdfworkspace.test.pdfprovider";
    public static final String FIXTURE_NAME = "provider-fixture.pdf";
    public static final String REVOKE_READ_GRANT = "revoke-read-grant";
    public static final String GRANT_READ_TO_SENDER = "grant-read-to-sender";
    public static final Uri FIXTURE_URI = Uri.parse("content://" + AUTHORITY + "/" + FIXTURE_NAME);

    private File fixture;

    @Override
    public boolean onCreate() {
        fixture = new File(requireContext().getCacheDir(), FIXTURE_NAME);
        PdfDocument document = new PdfDocument();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        paint.setTextSize(24f);
        try {
            for (int pageNumber = 1; pageNumber <= 3; pageNumber++) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(595, 842, pageNumber).create();
                PdfDocument.Page page = document.startPage(info);
                Canvas canvas = page.getCanvas();
                canvas.drawColor(Color.WHITE);
                canvas.drawText("Synthetic provider PDF page " + pageNumber, 50f, 100f, paint);
                document.finishPage(page);
            }
            try (FileOutputStream output = new FileOutputStream(fixture)) {
                document.writeTo(output);
            }
        } catch (IOException error) {
            throw new IllegalStateException("Could not create synthetic provider PDF.", error);
        } finally {
            document.close();
        }
        return true;
    }

    @Override
    public Cursor query(
            Uri uri,
            String[] projection,
            String selection,
            String[] selectionArgs,
            String sortOrder
    ) {
        requireFixture(uri);
        String[] columns = projection == null
                ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}
                : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] row = new Object[columns.length];
        for (int index = 0; index < columns.length; index++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[index])) {
                row[index] = FIXTURE_NAME;
            } else if (OpenableColumns.SIZE.equals(columns[index])) {
                row[index] = fixture.length();
            }
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return uri.getLastPathSegment() != null && uri.getLastPathSegment().equals(FIXTURE_NAME)
                ? "application/pdf"
                : null;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        requireFixture(uri);
        if (!"r".equals(mode)) {
            throw new FileNotFoundException("Synthetic PDF fixture is read-only.");
        }
        return ParcelFileDescriptor.open(fixture, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Synthetic PDF provider is read-only.");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Synthetic PDF provider is read-only.");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Synthetic PDF provider is read-only.");
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if (GRANT_READ_TO_SENDER.equals(method)) {
            int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
            if (extras != null && extras.getBoolean("persistable")) {
                flags |= Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION;
            }
            requireContext().grantUriPermission(arg, FIXTURE_URI, flags);
            return Bundle.EMPTY;
        }
        if (!REVOKE_READ_GRANT.equals(method)) {
            return super.call(method, arg, extras);
        }
        Uri uri = Uri.parse(arg);
        requireFixture(uri);
        requireContext().revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Bundle.EMPTY;
    }

    private void requireFixture(Uri uri) {
        if (!AUTHORITY.equals(uri.getAuthority()) || !FIXTURE_NAME.equals(uri.getLastPathSegment())) {
            throw new IllegalArgumentException("Unknown synthetic PDF fixture: " + uri);
        }
    }

}
