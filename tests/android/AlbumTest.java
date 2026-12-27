package ink.glance.study;

import static org.junit.Assert.*;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore.Images.Media;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AlbumTest {
  public static class Pictures extends ContentProvider {
    Map<Uri, ContentValues> rows = new HashMap<>();
    Map<Uri, File> files = new HashMap<>();

    public boolean onCreate() {
      return true;
    }

    public Uri insert(Uri u, ContentValues v) {
      Uri item = ContentUris.withAppendedId(u, rows.size() + 1);
      rows.put(item, new ContentValues(v));
      files.put(item, new File(getContext().getCacheDir(), "photo-" + rows.size()));
      return item;
    }

    public int update(Uri u, ContentValues v, String selection, String[] args) {
      rows.get(u).putAll(v);
      return 1;
    }

    public int delete(Uri u, String selection, String[] args) {
      rows.remove(u);
      return 1;
    }

    public Cursor query(Uri u, String[] cols, String selection, String[] args, String sort) {
      MatrixCursor cursor = new MatrixCursor(cols);
      if (rows.containsKey(u)) {
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String col : cols)
          row.add(rows.get(u).getAsString(col) + (col.equals(Media.RELATIVE_PATH) ? "/" : ""));
      }
      return cursor;
    }

    public String getType(Uri u) {
      return "image/jpeg";
    }

    public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
      return ParcelFileDescriptor.open(
          files.get(u),
          mode.equals("r")
              ? ParcelFileDescriptor.MODE_READ_ONLY
              : ParcelFileDescriptor.MODE_CREATE
                  | ParcelFileDescriptor.MODE_WRITE_ONLY
                  | ParcelFileDescriptor.MODE_TRUNCATE);
    }
  }

  @Test
  public void preserveRows() throws Exception {
    Pictures p = Robolectric.buildContentProvider(Pictures.class).create("media").get();
    Book b = new Book(RuntimeEnvironment.getApplication());
    b.put("fixed", 1);
    b.set("scope", "あい");
    assertEquals(15, FixedAlbum.refresh(b));
    assertEquals(0, FixedAlbum.refresh(b));
    String[] uris = new String[15];
    for (int j = 0; j < 15; j++) uris[j] = b.get("slotUri" + j, "");
    b.put("seenあ", 1);
    for (int m : Memory.MODES) {
      Memory c = new Memory();
      c.review(true, b.today() - 2, false, -1);
      c.review(true, b.today(), false, -1);
      b.set("fs" + m + "あ", c.save());
    }
    assertTrue(FixedAlbum.refresh(b) > 0);
    b.set("scope", "う");
    assertEquals(15, FixedAlbum.refresh(b));
    b.put("studyHints", Caption.AUTO);
    assertEquals(0, FixedAlbum.refresh(b));
    for (int m : new int[] {0, 2, 9}) {
      Memory c = new Memory();
      c.review(true, b.today() - 3, false, -1);
      c.review(true, b.today(), false, -1);
      b.set("fs" + m + "う", c.save());
    }
    assertEquals(15, FixedAlbum.refresh(b));
    assertEquals(0, FixedAlbum.refresh(b));
    assertEquals(15, p.rows.size());
    for (int j = 0; j < 15; j++) {
      assertEquals(uris[j], b.get("slotUri" + j, ""));
      assertEquals(2, b.num("slotIndex" + j, -1));
      assertEquals(
          FixedAlbum.name(j) + ".jpg",
          p.rows.get(Uri.parse(uris[j])).getAsString(Media.DISPLAY_NAME));
    }
    File changed = p.files.get(Uri.parse(uris[0]));
    try (FileOutputStream out = new FileOutputStream(changed)) {
      out.write(9);
    }
    b.set("scope", "あ");
    assertThrows(IOException.class, () -> FixedAlbum.refresh(b));
    assertEquals(1, changed.length());
  }
}
