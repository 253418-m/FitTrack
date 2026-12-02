package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.calculator.domain.*
import org.junit.Assert.*
import org.junit.Test

class CalculatorTest {
 private val evaluate=EvaluateCalculator()
 private val sample=CalculatorInput(weight="70",height="172",age="25",months="0")
 @Test fun referenceAndBothSexes(){
  val male=evaluate(sample).result!!
  assertEquals(23.6614,male.bmi!!,0.001)
  assertEquals(BmiCategory.NORMAL,male.category)
  assertEquals(1655.0,male.basal!!,0.001)
  assertEquals(2565.25,male.maintenance!!,0.001)
  assertEquals(1489.0,evaluate(sample.copy(sex=FormulaSex.WOMAN)).result!!.basal!!,0.001)
  ActivityLevel.entries.forEach { assertEquals(1655*it.factor,evaluate(sample.copy(activity=it)).result!!.maintenance!!,0.001) }
 }
 @Test fun ageAndBoundaries(){
  listOf(0,1).forEach { assertNull(evaluate(sample.copy(age="$it")).result!!.bmi) }
  listOf(2,18).forEach { val r=evaluate(sample.copy(age="$it")).result!!;assertNotNull(r.bmi);assertNotNull(r.category);assertNotNull(r.basal) }
  val at19=evaluate(sample.copy(weight="60",height="166",age="19")).result!!
  assertEquals(BmiCategory.NORMAL,at19.category)
  assertEquals(1547.5,at19.basal!!,0.001)
  assertEquals(2398.625,at19.maintenance!!,0.001)
  val woman19=evaluate(sample.copy(weight="60",height="166",age="19",sex=FormulaSex.WOMAN)).result!!
  assertEquals(BmiCategory.NORMAL,woman19.category)
  assertEquals(1381.5,woman19.basal!!,0.001)
  assertEquals(2141.325,woman19.maintenance!!,0.001)
  assertEquals(1432.0,evaluate(sample.copy(age="79")).result!!.basal!!,0.001)
  assertEquals(1331.0,evaluate(sample.copy(age="90",sex=FormulaSex.WOMAN)).result!!.basal!!,0.001)
  listOf(20,78,79).forEach { assertNotNull(evaluate(sample.copy(age="$it")).result!!.basal) }
  listOf("18.49" to BmiCategory.UNDERWEIGHT,"18.5" to BmiCategory.NORMAL,"25" to BmiCategory.OVERWEIGHT,"30" to BmiCategory.OBESITY).forEach { (w,c)->assertEquals(c,evaluate(sample.copy(weight=w,height="100")).result!!.category) }
 }
 @Test fun viewModelUpdatesReactivelyAndStartsFreshPerAccount(){
  val first=com.upchiapas.fittrack.features.calculator.presentation.CalculatorViewModel(evaluate)
  assertEquals(CalculatorInput(),first.state.value.input)
  assertFalse(first.state.value.evaluation.weightError)
  assertNull(first.state.value.evaluation.result)
  first.calculate()
  assertTrue(first.state.value.evaluation.weightError)
  first.update(sample.copy(weight="80,5",age="19"))
  assertNull(first.state.value.evaluation.result)
  first.calculate()
  assertEquals(80.5 / 1.72 / 1.72,first.state.value.evaluation.result!!.bmi!!,0.0001)
  assertNotNull(first.state.value.evaluation.result!!.basal)
  first.update(first.state.value.input.copy(age="-1"))
  assertTrue(first.state.value.evaluation.ageError)
  assertNull(first.state.value.evaluation.result)
  val other=com.upchiapas.fittrack.features.calculator.presentation.CalculatorViewModel(evaluate)
  assertEquals("",other.state.value.input.weight)
 }
 @Test fun confirmedValuesReturnAfterEditingAndRecalculation(){
  val vm=com.upchiapas.fittrack.features.calculator.presentation.CalculatorViewModel(evaluate)
  vm.update(sample); vm.calculate()
  val result=vm.state.value.evaluation.result!!
  assertEquals(BmiCategory.NORMAL,result.category)
  assertEquals(23.6614,result.bmi!!,0.001)
  assertEquals(1655.0,result.basal!!,0.001)
  assertEquals(2565.25,result.maintenance!!,0.001)
  listOf("48" to BmiCategory.UNDERWEIGHT,"80" to BmiCategory.OVERWEIGHT,"95" to BmiCategory.OBESITY).forEach { (weight,category)->
   vm.update(sample.copy(weight=weight))
   assertNull(vm.state.value.evaluation.result)
   vm.calculate()
   assertEquals(category,vm.state.value.evaluation.result!!.category)
  }
 }
 @Test fun pediatricEnergyAndMonths(){
  val infant=evaluate(sample.copy(weight="3.5",height="50",age="0",months="0")).result!!
  assertEquals(BmiCategory.NORMAL,infant.category)
  assertEquals(159.15,infant.basal!!,0.001)
  assertEquals(427.26,infant.maintenance!!,0.001)
  assertNull(evaluate(sample.copy(weight="3.5",height="44",age="0",months="0")).result!!.category)
  val child=evaluate(sample.copy(weight="15",height="100",age="3",months="0")).result!!
  assertEquals(835.5,child.basal!!,0.001)
  assertEquals(1215.75,child.maintenance!!,0.001)
  listOf("", "-1", "12", "1.5").forEach { assertTrue(evaluate(sample.copy(age="19",months=it)).monthsError) }
  assertFalse(evaluate(sample.copy(age="20",months="")).monthsError)
 }
 @Test fun cdcReferenceCoverageAndBoundaries(){
  FormulaSex.entries.forEach { sex ->
   (24..239).forEach { month ->
    val t=CdcBmiReference.thresholds(sex,month)!!
    assertTrue(t.p5 < t.p85 && t.p85 < t.p95)
   }
   listOf(24,25,120,228,239).forEach { month ->
    val t=CdcBmiReference.thresholds(sex,month)!!
    assertEquals(BmiCategory.UNDERWEIGHT,CdcBmiReference.category(t.p5-0.000001,sex,month))
    assertEquals(BmiCategory.NORMAL,CdcBmiReference.category(t.p5,sex,month))
    assertEquals(BmiCategory.OVERWEIGHT,CdcBmiReference.category(t.p85,sex,month))
    assertEquals(BmiCategory.OBESITY,CdcBmiReference.category(t.p95,sex,month))
   }
   assertNull(CdcBmiReference.thresholds(sex,23))
   assertNull(CdcBmiReference.thresholds(sex,240))
  }
  val cdc=CdcBmiReference.thresholds(FormulaSex.MAN,24)!!
  assertEquals(14.7192925718,cdc.p5,0.00000001)
  assertEquals(18.1195492361,cdc.p85,0.00000001)
  val before=evaluate(sample.copy(weight="12",height="85",age="1",months="11")).result!!
  val after=evaluate(sample.copy(weight="12",height="85",age="2",months="0")).result!!
  assertNull(before.bmi); assertNotNull(before.category)
  assertNotNull(after.bmi); assertNotNull(after.category)
  assertNotNull(evaluate(sample.copy(age="19",months="11")).result!!.category)
  assertNotNull(evaluate(sample.copy(age="20")).result!!.category)
 }
 @Test fun invalidInputs(){
  listOf("","0","-1","NaN","1e999","1,2,3").forEach { assertNull(evaluate(sample.copy(weight=it)).result) }
  assertNotNull(evaluate(sample.copy(weight="70,5",height="172.5",age="0")).result)
  listOf("-1","1.5","999999999999999999999").forEach { assertTrue(evaluate(sample.copy(age=it)).ageError) }
 }
}