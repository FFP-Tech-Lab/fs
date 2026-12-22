package com.nativemodule

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.lynx.tasm.LynxViewBuilder

// FileSystemModule needs a ComponentActivity to receive picker results via ActivityResultRegistry.
class MainActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val lynxView =
      LynxViewBuilder()
        .setTemplateProvider(AssetTemplateProvider(this))
        .build(this)
    setContentView(lynxView)
    lynxView.renderTemplateUrl("main.lynx.bundle", "")
  }
}
