# Audio provenance · NotPulse 2.49.0

This inventory covers audio distributed with the full client. It excludes user uploads to the league. Lite has no bundled PHL audio.

| Files | Origin |
| --- | --- |
| period1–3, siren, whistle, inspect, hit0–2, kit0_0 through kit3_3 | Procedural effects synthesized by [arena_effects.py](tools/arena_effects.py). No source recordings, external samples, speech voices or copied organ tracks. The 16 tactical cues are distinct knock patterns with text captions. |
| fan0–7 | Project supporter sounds synthesized by [support_sounds.py](tools/support_sounds.py). |
| whistle.pcm | The same synthesized whistle as the Ogg version. Raw mono signed 16-bit PCM at 48 kHz for the optional voice integration. |
| tip.ogg | Original AI-generated notification effect made for NotPulse with OpenAI Sound. Trimmed and converted to mono Ogg Vorbis. No Dota audio was imported. |

The five previously supplied arena recordings and old sampled voice packs are excluded. A free download alone was not used as evidence of redistribution rights. Team uploads remain the responsibility of the uploader. Share only recordings you have permission to distribute.

## Verification

Run the scripts from the repository root with Python 3 and FFmpeg with libvorbis on PATH. Use a disposable checkout because regeneration writes to the assets directory. Ogg file headers can differ between runs. In the 2.49.0 release check, the decoded PCM of all 33 script-generated Ogg files matched the shipped effects. The raw whistle also matched byte for byte. The independent tip effect is included below by hash.

| Packaged file | SHA-256 |
| --- | --- |
| fan0.ogg | `884eb69ce1d0f28000a4efb27d9ce4e8602f5419f136bb8b9551d3cea15be4de` |
| fan1.ogg | `1ade156908f768fe4893100fa73c3863fa449fa0859c7cd1884b46fc6fe1c9e6` |
| fan2.ogg | `7e2a21d78542f65e990ef8cefae5127ec3f94adb3cf6341caae9ef1c1fa9de1e` |
| fan3.ogg | `73f617ba83b4015dc5f35a92c14e57129787dff52f00b5c6976a2dd4a837ae1b` |
| fan4.ogg | `36a66f461955fb6ed5c1553cc24a798734778136437703310d0283c86b05986e` |
| fan5.ogg | `e0eca94f38530cf507e1c9f25208977432193f8055c00d3b87a2563092035503` |
| fan6.ogg | `9f01d0b7e344b71dae7613c543a5d2454865bad30f917c1d3b5b027b8176273b` |
| fan7.ogg | `22e50a0865797bdc4c299c233eba8880ba189a6e40067e6978d167a99c320756` |
| hit0.ogg | `f2262b03f1cde4b106a661c4698864c75ef9386db0fe4ea126da0f3e6c593792` |
| hit1.ogg | `dace054403dfa1978510156b05df87ce4926b55f06fd448ed64aa66c5f68aa6a` |
| hit2.ogg | `b128864339a3d8f1d048a092b12d01b171a4b80e45f9fd05c08da317094309c9` |
| inspect.ogg | `7df90038db4b4b5771a0602855559fa76b58034939b48b847cf4feccfac9d289` |
| kit0_0.ogg | `f169bcf81a15bff0db5faaf04ad93caf4ed4bb1edc6983723d881a07770a2dec` |
| kit0_1.ogg | `6d3b04214d9ec75aa2b49824690ca7fdc1133fa1dd4cc19fd97a97623b735987` |
| kit0_2.ogg | `e59eb445b0ecbe2c989eeb37cb065457a50b4ae3254a95367e718cfc33a629dc` |
| kit0_3.ogg | `74e13580083de335be45aeeff831e990de3fb11a39a902dcfc8ab1a83c125d87` |
| kit1_0.ogg | `abe984bc87453f2e8e4123abbfebed0b7da8d07f19ca602bcb2953ba51c34abb` |
| kit1_1.ogg | `69ba0899d8adb5314c8f52734c52683ccab09d11563ded9767c282ab78fa04bb` |
| kit1_2.ogg | `175f93447dc885d41f1f040d38e21dfd0a774d3f422c540d656de083803400a0` |
| kit1_3.ogg | `859d086d139716ba2389ddb7b8e4287dd4714e15fff4fced98b12d17c3fd1b29` |
| kit2_0.ogg | `12d8e3521e57cafec0816cb112e06ae14163c650c9a41aeae8da1f9feec6c4c0` |
| kit2_1.ogg | `f6001747ca890d38af3dba0e45cb34dd5748db303167f4ecf13621a42478092b` |
| kit2_2.ogg | `bf265042d17a1c515eeb394b265a880d45126cfdf4f48e38bb0219a6a2afb683` |
| kit2_3.ogg | `35914cfdd102ed9ba3ce058b24204c7a8684bb102192e3d45c78c5a8a8d9065e` |
| kit3_0.ogg | `659c501f82d8040e6c01f5d35efeee9ed33f5ab523cf482f183520f0ecfaef92` |
| kit3_1.ogg | `8d1f81673756abf8bf8398955b58b20efe5976c66e92b1d3641b5133c80da834` |
| kit3_2.ogg | `62186987b96061d4ce14771c5e373182b225ab997772456d7d67122284fb16aa` |
| kit3_3.ogg | `cf63f1144e11b9b53718510ddbdf95a63ed6f924af8108d1064a158698da21b2` |
| period1.ogg | `89fa6ca0f7be85d24d61877658d1ed4c4d79cd4fa04615d0596fd59bbffb6edc` |
| period2.ogg | `690a6b994b480af91ffc27872003b755fb49ada5abeda28d16d362c22d4db49a` |
| period3.ogg | `8e480df6badcf25c9fec3f9ae8790269a0f0ffb0e999d4d5f523db1c6f9e5f1d` |
| siren.ogg | `9c36e0dda4dbe0392f89926dac99c9e5c2e07957c8bc0926df3e32ff449b841d` |
| tip.ogg | `4dd0f3ecc89703d8600c0530d41fe3e8e808684c753322bb89bf1aeb4e427a7b` |
| whistle.ogg | `4409f9bf4c78df7681de7e04107a840e6118049eac211c2dab641ce8a603a9c1` |
| whistle.pcm | `2022c8d98154d1b00c440400a2dc66f2c31acae159932de654be4b379f65c647` |
