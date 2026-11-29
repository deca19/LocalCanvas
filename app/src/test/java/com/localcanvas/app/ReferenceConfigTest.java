package com.localcanvas.app;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ReferenceConfigTest {
    @Test public void roundTripsMultipleReferenceRoles() throws Exception {
        ReferenceConfig c=new ReferenceConfig(); c.add(new ReferenceConfig.Item(ReferenceConfig.Role.CHARACTER,"/a.png",.8f,.9f,true)); c.add(new ReferenceConfig.Item(ReferenceConfig.Role.STYLE,"/b.png",.5f,.7f,false));
        assertEquals(2,ReferenceConfig.fromJson(new JSONObject(c.toJson().toString())).list().size());
    }
    @Test public void rejectsInvalidRanges(){
        assertThrows(IllegalArgumentException.class,()->new ControlNetBindingSet.Binding("canny","/a","canny","",.8f,true,.8f,.2f,512));
        assertThrows(IllegalArgumentException.class,()->new ReferenceConfig.Item(ReferenceConfig.Role.STYLE,"/a",3f,.5f,false));
    }
}
