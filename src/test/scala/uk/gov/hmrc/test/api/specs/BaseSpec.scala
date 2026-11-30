/*
 * Copyright 2024 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.api.specs

import org.scalatest.featurespec.AnyFeatureSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{Assertion, GivenWhenThen}
import play.api.libs.json.{JsValue, Json}
import play.api.libs.ws.StandaloneWSResponse
import uk.gov.hmrc.api.client.HttpClientHelper
import uk.gov.hmrc.test.api.conf.TestConfiguration
import uk.gov.hmrc.test.api.testdata.BankAccounts.BankAccount
import play.api.libs.json.*

import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

trait BaseSpec extends AnyFeatureSpec with GivenWhenThen with Matchers with HttpClientHelper {

  val graphDataTestOnlyEndpoint = s"$graphDatabaseUrl/test-only/str/vertex-data"
  val checkInsightsEndpoint     = s"$baseUrl/check/insights"
  val gatewayRequestHeaders     = Seq("User-Agent" -> TestConfiguration.userAgent)
  val directRequestHeaders      = gatewayRequestHeaders ++ Seq(
    "Authorization" -> "Basic YmFuay1hY2NvdW50LWluc2lnaHRzLXByb3h5OmxvY2FsLXRlc3QtdG9rZW4="
  )

  def createGraphData(
    numberOfEntries: Int,
    attributeId: String,
    vertexType: String = "bank_account",
    hopsToClosestRisky: Int = 2,
    batchInsertSize: Int = 101
  ): Unit = {
    val request = Json.stringify(
      Json.obj(
        "randomEntriesToGenerate" -> numberOfEntries,
        "batchInsertSize"         -> batchInsertSize,
        "vertexRecords"           -> Seq(
          Json.obj(
            "vertexId"           -> 1,
            "attributeId"        -> attributeId,
            "data"               -> "{}",
            "vertexType"         -> vertexType,
            "hopsToClosestRisky" -> hopsToClosestRisky
          )
        )
      )
    )

    createGraphDataFromRequest(request)
  }

  def createGraphDataFromRequest(request: String): Unit = {
    val response     = Await.result(post(graphDataTestOnlyEndpoint, request), 10.seconds)
    val responseBody = response.body
    responseBody should include regex "Generated \\d+ vertices"
    assert(response.status == 200)
  }

  def clearGraphData(): Assertion = {
    val response     = Await.result(delete(graphDataTestOnlyEndpoint), 10.seconds)
    val responseBody = response.body
    responseBody should include regex "Deleted \\d+ vertices"
  }

  def postCheckBankAccountInsightsRequest(
    sortCode: String,
    accountNumber: String,
    includeGraphInsights: Option[Boolean] = None
  ): StandaloneWSResponse = {
    val base    = Json.obj("sortCode" -> sortCode, "accountNumber" -> accountNumber)
    val request = Json.stringify(
      includeGraphInsights.fold(base)(include => base ++ Json.obj("includeGraphInsights" -> include))
    )
    Await.result(post(checkInsightsEndpoint, request, gatewayRequestHeaders *), 10.seconds)
  }

  def postInvalidPayloadRequest(payload: String): StandaloneWSResponse =
    Await.result(post(checkInsightsEndpoint, payload, gatewayRequestHeaders *), 10.seconds)

  def validateWatchListedBankAccountPayload(
    sortCode: String,
    accountNumber: String,
    includeGraphInsights: Option[Boolean] = None
  ): Unit = {
    val response = postCheckBankAccountInsightsRequest(sortCode, accountNumber, includeGraphInsights)
    val json     = Json.parse(response.body)
    assert(response.status == 200)
    assert((json \ "riskScore").asOpt[Int].contains(100))
    assert((json \ "reason").asOpt[String].contains("ACCOUNT_ON_WATCH_LIST"))
    if (!includeGraphInsights.contains(true))
      assert((json \ "graphData").isEmpty)
  }

  def validateSafeBankAccountPayload(
    sortCode: String,
    accountNumber: String,
    includeGraphInsights: Option[Boolean] = None
  ): Unit = {
    val response = postCheckBankAccountInsightsRequest(sortCode, accountNumber, includeGraphInsights)
    val json     = Json.parse(response.body)
    assert(response.status == 200)
    assert((json \ "riskScore").asOpt[Int].contains(0))
    assert((json \ "reason").asOpt[String].contains("ACCOUNT_NOT_ON_WATCH_LIST"))
    if (!includeGraphInsights.contains(true))
      assert((json \ "graphData").isEmpty)
  }

  def postBankAccountRequest(
    url: String,
    bankAccount: BankAccount,
    headers: (String, String)*
  ): StandaloneWSResponse = {
    val request =
      Json.stringify(Json.obj("sortCode" -> bankAccount.sortCode, "accountNumber" -> bankAccount.accountNumber))
    Await.result(post(url, request, headers *), 10.seconds)
  }

  def validateBankAccountRiskResponse(
    response: StandaloneWSResponse,
    expectedScore: Int,
    expectedReason: String
  ): JsValue = {
    assert(response.status == 200, response.body)
    val json = Json.parse(response.body)
    assert((json \ "riskScore").asOpt[Int].contains(expectedScore))
    assert((json \ "reason").asOpt[String].contains(expectedReason))
    assert((json \ "correlationId").asOpt[String].exists(_.nonEmpty))
    json
  }

  def validateFraudulentGraphBankAccountPayload(
    sortCode: String,
    accountNumber: String,
    isOnWatchlist: Boolean
  ): Unit = {
    val response  = postCheckBankAccountInsightsRequest(sortCode, accountNumber, Some(true))
    val json      = Json.parse(response.body)
    val graphData = json \ "graphData"
    val accountId = BankAccount(sortCode, accountNumber).attributeId

    assert(response.status == 200)
    assert((json \ "riskScore").asOpt[Int].contains(100))
    assert((graphData \ "hops").asOpt[Int].contains(0))
    assert((graphData \ "avgHops").asOpt[BigDecimal].exists(_ >= 0))
    val reasons = (graphData \ "reasons").as[Seq[String]]
    assert(reasons.exists(_.contains(s"BANK_ACCOUNT '$accountId' has been previously marked as Fraud.")))
    if (isOnWatchlist)
      assert((json \ "reason").asOpt[String].contains("ACCOUNT_ON_WATCH_LIST"))
    else
      assert((json \ "reason").asOpt[String].exists(reasons.contains))
  }

  def validateIppResponse(
    url: String,
    bankAccount: BankAccount,
    expectedScore: Int,
    expectedReason: String,
    expectedRelationships: Seq[JsValue],
    headers: (String, String)*
  ): JsValue = {
    val response = postBankAccountRequest(url, bankAccount, headers *)
    val json     = Json.parse(response.body)
    info("Full response:")
    info(Json.prettyPrint(json))

    assert(response.status == 200, response.body)
    assert((json \ "sortCode").asOpt[String].contains(bankAccount.sortCode))
    assert((json \ "accountNumber").asOpt[String].contains(bankAccount.accountNumber))
    assert((json \ "correlationId").asOpt[String].exists(_.nonEmpty))
    assert((json \ "insights" \ "risk" \ "riskScore").asOpt[Int].contains(expectedScore))
    assert((json \ "insights" \ "risk" \ "reason").asOpt[String].contains(expectedReason))
    assert((json \ "insights" \ "relationships").asOpt[Seq[JsValue]].contains(expectedRelationships))
    json
  }

  def postInvalidEndpoint(invalidEndpoint: String): StandaloneWSResponse = {
    val request = Json.stringify(Json.obj("sortCode" -> "830828", "accountNumber" -> "31857475"))

    val response: StandaloneWSResponse =
      Await.result(
        invalidPostRequest(invalidEndpoint, request, gatewayRequestHeaders *),
        10.seconds
      )
    response
  }
}
