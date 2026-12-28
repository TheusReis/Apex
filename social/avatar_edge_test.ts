import { unpackAvatar, storeAvatar, cleanAvatars } from "./supabase/functions/social/avatars.ts";
import assert from "node:assert/strict";
const id = "f952511d-fae0-4706-90d6-bb0842fc7fc1";
const config = {origin:"https://ik.imagekit.io/test", privateKey:"test"};
Deno.test("only bounded WebP containers are accepted", () => {
  assert.equal(unpackAvatar("not a webp"), undefined);
  assert.equal(unpackAvatar("A".repeat(666669)), undefined);
  const b = new Uint8Array(30);
  const view = new DataView(b.buffer);
  b.set(new TextEncoder().encode("RIFF....WEBPVP8 "));
  view.setUint32(4,22,true); view.setUint32(16,10,true);
  b.set([157,1,42,0,1,0,1],23);
  const payload = () => btoa(String.fromCharCode(...b));
  assert.equal(unpackAvatar(payload())?.length,30);
  b[27]=2;
  assert.equal(unpackAvatar(payload()), undefined);
});
Deno.test("failed storage cannot replace the profile, failed deletion is retried", async () => {
  const original=globalThis.fetch;
  try {
    let fail=true, saved=false, ack=false;
    const calls:string[]=[];
    globalThis.fetch = async (input, init) => {
      const req = new Request(input,init);
      assert.equal(req.headers.get("authorization"),"Basic "+btoa("test:"));
      const file={fileId:"abc",filePath:"/avatars/"+id+".webp",url:config.origin+"/avatars/"+id+".webp"};
      calls.push(req.method);
      if(req.method==="POST"){
        assert.equal(req.url,"https://upload.imagekit.io/api/v1/files/upload");
        const values=await req.formData();
        assert.equal(values.get("fileName"),id+".webp");
        assert.equal(values.get("folder"),"/avatars");
        return Response.json(file,{status:fail?403:200});
      }
      if(req.method==="GET")return Response.json([{filePath:"/other/file",fileId:"other"},file]);
      assert.equal(req.url,"https://api.imagekit.io/v1/files/abc");
      return new Response(null,{status:fail?403:204});
    };
    const rpc = async (name:string, params:Record<string,unknown>) => {
      if(name==="social_imagekit_due")return [{object_id:id,file_id:"abc",expired:false}];
      if(name==="social_avatar_cleanup"){
        if((params.p_done as string[]).includes(id))ack=true;
        return ack?[]:[id];
      }
      assert.equal(params.p_owner,"user");
      if(name==="social_avatar_prepare")return id;
      assert.equal(name,"social_imagekit_commit");
      assert.equal(params.p_file,"abc");
      assert.equal(params.p_id,id);
      saved=true;return true;
    };
    const upload=()=>storeAvatar(config,rpc,"user",{},new Uint8Array([1]));
    await assert.rejects(upload);
    assert(!saved);
    fail=false;
    assert.equal(await upload(),"r2:"+id);
    assert(saved);
    fail=true;await cleanAvatars(config,rpc);assert(!ack);
    fail=false;await cleanAvatars(config,rpc);assert(ack);
    assert.deepEqual(calls,["POST","POST","DELETE","DELETE"]);
  } finally {globalThis.fetch=original;}
});
