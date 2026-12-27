package app.trail.explorer;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;

final class Ledger extends SQLiteOpenHelper {
    Ledger(Context c){super(c,"trail.db",null,1);}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE routes(name TEXT PRIMARY KEY, total INTEGER, budget INTEGER)");
        db.execSQL("CREATE TABLE chests(route TEXT,id INTEGER,state TEXT,actual INTEGER,expected INTEGER,PRIMARY KEY(route,id))");
    }
    public void onUpgrade(SQLiteDatabase db,int old,int next){throw new IllegalStateException("Unsupported schema");}
    List<String> names(){
        List<String> names=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT name FROM routes ORDER BY rowid DESC",null)){
            while(c.moveToNext())names.add(c.getString(0));
        }
        return names;
    }
    Progress read(String route){
        Progress p=new Progress();
        SQLiteDatabase db=getReadableDatabase();
        try(Cursor c=db.rawQuery("SELECT total,budget FROM routes WHERE name=?",new String[]{route})){
            if(c.moveToFirst()){p.total=c.getInt(0);p.budget=c.getInt(1);}
        }
        try(Cursor c=db.rawQuery("SELECT id,state,actual,expected FROM chests WHERE route=?",new String[]{route})){
            while(c.moveToNext())p.rows.put(c.getInt(0),new Progress.Chest(c.getInt(0),c.getString(1),c.getInt(2),c.getInt(3)));
        }
        p.calculate();
        return p;
    }
    void save(String name,Progress p){
        p.validate();
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR REPLACE INTO routes VALUES (?,?,?)",new Object[]{name,p.total,p.budget});
            db.delete("chests","route=?",new String[]{name});
            for(Progress.Chest x:p.rows.values())db.execSQL("INSERT INTO chests VALUES (?,?,?,?,?)",
                new Object[]{name,x.id,x.state,x.actual,x.expected});
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }
}
