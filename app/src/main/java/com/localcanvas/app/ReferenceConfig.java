package com.localcanvas.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Persistable reference preset; this is not claimed to be a proprietary reference model. */
public final class ReferenceConfig {
    public enum Role { CHARACTER, STYLE, OUTFIT, COMPOSITION, COLOR }
    public static final class Item {
        public final Role role; public final String path; public final float weight; public final float fidelity; public final boolean preferSameOutfit;
        public Item(Role role, String path, float weight, float fidelity, boolean preferSameOutfit) {
            if (role == null || path == null || path.trim().isEmpty()) throw new IllegalArgumentException("참조 항목이 올바르지 않습니다.");
            if (!Float.isFinite(weight) || weight < 0 || weight > 2 || !Float.isFinite(fidelity) || fidelity < 0 || fidelity > 1) throw new IllegalArgumentException("참조 강도 범위를 확인하세요.");
            this.role=role; this.path=path.trim(); this.weight=weight; this.fidelity=fidelity; this.preferSameOutfit=preferSameOutfit;
        }
        JSONObject toJson() throws JSONException { return new JSONObject().put("role",role.name()).put("path",path).put("weight",weight).put("fidelity",fidelity).put("preferSameOutfit",preferSameOutfit); }
        static Item fromJson(JSONObject o) { return new Item(Role.valueOf(o.optString("role","STYLE")),o.optString("path"),(float)o.optDouble("weight",.8),(float)o.optDouble("fidelity",.8),o.optBoolean("preferSameOutfit",false)); }
    }
    private final List<Item> items=new ArrayList<>();
    public void add(Item item){ if(items.size()>=16) throw new IllegalArgumentException("참조 이미지는 최대 16장까지 지원합니다."); items.add(item); }
    public List<Item> list(){return Collections.unmodifiableList(items);}
    public JSONObject toJson() throws JSONException { JSONArray a=new JSONArray(); for(Item i:items)a.put(i.toJson()); return new JSONObject().put("schemaVersion",1).put("items",a); }
    public static ReferenceConfig fromJson(JSONObject root){ ReferenceConfig out=new ReferenceConfig(); JSONArray a=root==null?null:root.optJSONArray("items"); if(a==null)return out; for(int i=0;i<a.length();i++)try{out.add(Item.fromJson(a.getJSONObject(i)));}catch(Exception ignored){} return out; }
}
