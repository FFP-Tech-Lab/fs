package com.nativemodule

import android.app.Application
import com.facebook.drawee.backends.pipeline.Fresco
import com.facebook.imagepipeline.core.ImagePipelineConfig
import com.facebook.imagepipeline.memory.PoolConfig
import com.facebook.imagepipeline.memory.PoolFactory
import com.lynx.service.http.LynxHttpService
import com.lynx.service.image.LynxImageService
import com.lynx.service.log.LynxLogService
import com.lynx.tasm.LynxEnv
import com.lynx.tasm.service.LynxServiceCenter

class MainApplication : Application() {

  override fun onCreate() {
    super.onCreate()
    initLynxService()
    LynxEnv.inst().init(this, null, null, null)
    LynxEnv.inst().registerModule(FileSystemModule.NAME, FileSystemModule::class.java)
  }

  private fun initLynxService() {
    val factory = PoolFactory(PoolConfig.newBuilder().build())
    val builder = ImagePipelineConfig.newBuilder(applicationContext).setPoolFactory(factory)
    Fresco.initialize(applicationContext, builder.build())

    LynxServiceCenter.inst().registerService(LynxImageService.getInstance())
    LynxServiceCenter.inst().registerService(LynxLogService)
    LynxServiceCenter.inst().registerService(LynxHttpService)
  }
}
