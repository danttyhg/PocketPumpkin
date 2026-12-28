package com.pocketpumpkin.app;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Shows the server folder in the phone's Files app. */
public class FilesProvider extends DocumentsProvider {
    static final String AUTHORITY = "com.pocketpumpkin.app.files";
    static final String ROOT = "server";

    private static final String[] ROOT_COLUMNS = {
        Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE,
        Root.COLUMN_FLAGS, Root.COLUMN_ICON};
    private static final String[] DOC_COLUMNS = {
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
        Document.COLUMN_FLAGS, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED};

    @Override public boolean onCreate() { return true; }

    private File base() {
        File dir = new File(getContext().getFilesDir(), "server");
        dir.mkdirs();
        return dir;
    }

    /** Turns an ID into a file, refusing anything outside the server folder. */
    private File file(String id) throws FileNotFoundException {
        try {
            String top = base().getCanonicalPath();
            File f = id.equals(ROOT) ? base() : new File(base(), id.substring(ROOT.length() + 1));
            String path = f.getCanonicalPath();
            if (!path.equals(top) && !path.startsWith(top + File.separator)) {
                throw new FileNotFoundException(id);
            }
            return f;
        } catch (IOException e) {
            throw new FileNotFoundException(id);
        }
    }

    private String id(File f) {
        if (f.equals(base())) return ROOT;
        return ROOT + "/" + f.getPath().substring(base().getPath().length() + 1);
    }

    private void add(MatrixCursor cursor, File f) {
        boolean folder = f.isDirectory();
        String name = f.equals(base()) ? "Pocket Pumpkin" : f.getName();
        int flags = folder ? Document.FLAG_DIR_SUPPORTS_CREATE : Document.FLAG_SUPPORTS_WRITE;
        if (!f.equals(base())) {
            flags |= Document.FLAG_SUPPORTS_DELETE | Document.FLAG_SUPPORTS_RENAME;
        }
        String type = Document.MIME_TYPE_DIR;
        if (!folder) {
            int dot = name.lastIndexOf('.');
            String ext = name.substring(dot + 1).toLowerCase();
            type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (ext.equals("toml") || ext.equals("log") || ext.equals("json")) type = "text/plain";
            if (type == null) type = "application/octet-stream";
        }
        cursor.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, id(f))
            .add(Document.COLUMN_DISPLAY_NAME, name)
            .add(Document.COLUMN_MIME_TYPE, type)
            .add(Document.COLUMN_FLAGS, flags)
            .add(Document.COLUMN_SIZE, f.length())
            .add(Document.COLUMN_LAST_MODIFIED, f.lastModified());
    }

    @Override public Cursor queryRoots(String[] projection) {
        MatrixCursor c = new MatrixCursor(ROOT_COLUMNS);
        c.newRow()
            .add(Root.COLUMN_ROOT_ID, ROOT)
            .add(Root.COLUMN_DOCUMENT_ID, ROOT)
            .add(Root.COLUMN_TITLE, "Pocket Pumpkin")
            .add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE | Root.FLAG_SUPPORTS_IS_CHILD)
            .add(Root.COLUMN_ICON, android.R.drawable.ic_media_play);
        return c;
    }

    @Override public Cursor queryDocument(String documentId, String[] projection)
            throws FileNotFoundException {
        File f = file(documentId);
        if (!f.exists()) throw new FileNotFoundException(documentId);
        MatrixCursor c = new MatrixCursor(DOC_COLUMNS);
        add(c, f);
        return c;
    }

    @Override public Cursor queryChildDocuments(String parentId, String[] projection, String sort)
            throws FileNotFoundException {
        MatrixCursor c = new MatrixCursor(DOC_COLUMNS);
        File[] children = file(parentId).listFiles();
        if (children != null) {
            for (File child : children) {
                // The server program itself is left out so it can't be broken by accident.
                if (parentId.equals(ROOT) && child.getName().startsWith("pumpkin")
                        && !child.getName().endsWith(".toml")) continue;
                add(c, child);
            }
        }
        return c;
    }

    @Override public boolean isChildDocument(String parentId, String documentId) {
        return documentId.startsWith(parentId + "/");
    }

    @Override public ParcelFileDescriptor openDocument(String documentId, String mode,
            CancellationSignal signal) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.parseMode(mode));
    }

    @Override public String createDocument(String parentId, String type, String name)
            throws FileNotFoundException {
        File target = file(parentId + "/" + name.replace('/', '_'));
        for (int i = 1; target.exists(); i++) {
            target = file(parentId + "/" + i + "-" + name.replace('/', '_'));
        }
        try {
            boolean made = Document.MIME_TYPE_DIR.equals(type)
                ? target.mkdir() : target.createNewFile();
            if (!made) throw new FileNotFoundException("Could not create " + name);
        } catch (IOException e) {
            throw new FileNotFoundException("Could not create " + name);
        }
        return id(target);
    }

    @Override public void deleteDocument(String documentId) throws FileNotFoundException {
        if (documentId.equals(ROOT)) throw new FileNotFoundException("Cannot delete this folder");
        delete(file(documentId));
    }

    private void delete(File f) throws FileNotFoundException {
        File[] children = f.listFiles();
        if (children != null) for (File child : children) delete(child);
        if (!f.delete()) throw new FileNotFoundException("Could not delete " + f.getName());
    }

    @Override public String renameDocument(String documentId, String name)
            throws FileNotFoundException {
        if (documentId.equals(ROOT)) throw new FileNotFoundException("Cannot rename this folder");
        File from = file(documentId);
        File to = file(id(from.getParentFile()) + "/" + name.replace('/', '_'));
        if (to.exists() || !from.renameTo(to)) throw new FileNotFoundException("Could not rename");
        return id(to);
    }
}
