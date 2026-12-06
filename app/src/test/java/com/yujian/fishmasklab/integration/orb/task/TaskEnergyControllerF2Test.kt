package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskEnergyControllerF2Test {
  private val geometry = PerimeterPathGeometry(PhotoFrameGeometry(0f, 0f, 1000f, 1400f, 92f))

  @Test
  fun `contact event cannot precede the configured photo-contact endpoint`() {
    val controller = f2Controller()
    advance(controller, 349L, 0.01)

    assertFalse(controller.snapshot().contactReached)
    assertFalse(TaskEnergyEvent.BOTTOM_CONTACT_REACHED in controller.events)
    assertTrue("release eases close to the contact point", controller.snapshot().releaseProgress > 0.95f)

    advance(controller, 351L, 0.01)
    assertTrue(controller.snapshot().contactReached)
    assertTrue(TaskEnergyEvent.BOTTOM_CONTACT_REACHED in controller.events)
  }

  @Test
  fun `event cursor exposes each new milestone once without steady-state copies`() {
    val controller = f2Controller()
    assertEquals(listOf(TaskEnergyEvent.TASK_RELEASE_STARTED), controller.eventsSince(0))
    assertTrue(controller.eventsSince(controller.eventCount).isEmpty())

    advance(controller, 351L, 0.01)
    val contactIndex = 1
    assertEquals(listOf(TaskEnergyEvent.BOTTOM_CONTACT_REACHED), controller.eventsSince(contactIndex))
    assertTrue(controller.eventsSince(controller.eventCount).isEmpty())
  }

  @Test
  fun `milestone timestamps preserve substep crossings within a coarse render frame`() {
    val controller = f2Controller()
    advance(controller, 700L, 0.25)

    val contactMs = controller.eventElapsedMs(TaskEnergyEvent.BOTTOM_CONTACT_REACHED)!!
    val splitMs = controller.eventElapsedMs(TaskEnergyEvent.BOTTOM_SPLIT_STARTED)!!
    assertEquals(350L, contactMs)
    assertTrue("real split event stays within the 100ms upper tuning bound", splitMs - contactMs in 80L..100L)
    val leftBottomMs = controller.eventElapsedMs(TaskEnergyEvent.LEFT_BOTTOM_CORNER_PASSED)!!
    val rightBottomMs = controller.eventElapsedMs(TaskEnergyEvent.RIGHT_BOTTOM_CORNER_PASSED)!!
    assertTrue("right-side phase remains observable in controller time", rightBottomMs - leftBottomMs in 42L..50L)
    assertTrue("frame-end observation remains later than the event", controller.snapshot().elapsedMs > rightBottomMs)
  }

  @Test
  fun `F2 split corners ascent join and loop follow one monotonic logical path`() {
    val controller = f2Controller()
    advance(controller, 430L, 0.01)
    val atSplit = controller.snapshot()
    assertTrue(atSplit.leftProgress > 0f)
    assertTrue(atSplit.rightProgress < atSplit.leftProgress)

    advance(controller, 560L, 0.01)
    val atAscent = controller.snapshot()
    assertEquals(TaskEnergyStage.SIDE_ASCEND, atAscent.stage)
    assertTrue(atAscent.leftProgress >= atSplit.leftProgress)
    assertTrue(atAscent.rightProgress >= atSplit.rightProgress)

    advance(controller, 980L, 0.01)
    assertEquals(TaskEnergyStage.TOP_JOIN, controller.snapshot().stage)
    advance(controller, 1_210L, 0.01)
    assertEquals(TaskEnergyStage.PERIMETER_LOOP, controller.snapshot().stage)
    assertTrue(controller.snapshot().coverageComplete)
    assertTrue(TaskEnergyEvent.TOP_JOIN_COMPLETED in controller.events)
  }

  @Test
  fun `fixed substep timeline reaches the same progress at different frame sampling`() {
    val fine = f2Controller()
    val coarse = f2Controller()
    advance(fine, 1_100L, 1.0 / 120.0)
    advance(coarse, 1_100L, 1.0 / 30.0)

    assertEquals(fine.snapshot().leftProgress, coarse.snapshot().leftProgress, 0.0001f)
    assertEquals(fine.snapshot().rightProgress, coarse.snapshot().rightProgress, 0.0001f)
  }

  private fun f2Controller() = TaskEnergyController().apply {
    applyMotionProfile(F2MotionCurveProfile())
    restart()
  }

  private fun advance(controller: TaskEnergyController, targetMs: Long, stepSec: Double) {
    var elapsedMs = controller.snapshot().elapsedMs
    while (elapsedMs < targetMs) {
      val deltaSec = minOf(stepSec, (targetMs - elapsedMs) / 1000.0)
      controller.step(deltaSec, geometry)
      elapsedMs = controller.snapshot().elapsedMs
    }
  }
}
