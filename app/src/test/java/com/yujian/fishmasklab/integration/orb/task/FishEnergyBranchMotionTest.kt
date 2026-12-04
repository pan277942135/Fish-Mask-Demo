package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FishEnergyBranchMotionTest {

  @Test
  fun extensionIsSmoothAndWithinFrozenDuration() {
    val start = FishEnergyBranchMotion.evaluate(0L, null)
    val middle = FishEnergyBranchMotion.evaluate(200L, null)
    val arrival = FishEnergyBranchMotion.evaluate(FishEnergyBranchMotion.EXTEND_DURATION_MS, null)

    assertEquals(FishEnergyBranchMotionPhase.EXTENDING, start.phase)
    assertEquals(0f, start.renderProgress, 0f)
    assertTrue(middle.renderProgress in 0.49f..0.51f)
    assertEquals(FishEnergyBranchMotionPhase.ARRIVAL, arrival.phase)
    assertEquals(1f, arrival.renderProgress, 0f)
    assertTrue(arrival.arrivalReached)
  }

  @Test
  fun arrivalWaitsForAnActualReceiptAndRetractionDoesNotRevokeProgress() {
    val waiting = FishEnergyBranchMotion.evaluate(1_000L, null)
    val retractStart = FishEnergyBranchMotion.evaluate(1_000L, 1_000L)
    val retractMiddle = FishEnergyBranchMotion.evaluate(1_410L, 1_000L)
    val complete = FishEnergyBranchMotion.evaluate(1_820L, 1_000L)

    assertEquals(FishEnergyBranchMotionPhase.ARRIVAL, waiting.phase)
    assertTrue(waiting.arrivalReached)
    assertEquals(FishEnergyBranchMotionPhase.LOCAL_RETRACTING, retractStart.phase)
    assertEquals(1f, retractStart.branchProgress, 0f)
    assertTrue(retractMiddle.renderProgress < 1f)
    assertTrue(retractMiddle.renderProgress > 0f)
    assertEquals(1f, retractMiddle.branchProgress, 0f)
    assertEquals(FishEnergyBranchMotionPhase.COMPLETED, complete.phase)
    assertFalse(complete.arrivalReached)
    assertEquals(1f, complete.branchProgress, 0f)
    assertEquals(0f, complete.renderProgress, 0f)
  }
}
