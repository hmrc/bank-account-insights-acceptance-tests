/*
 * Copyright 2026 HM Revenue & Customs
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

import org.scalactic.Prettifier.default
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach}
import play.api.libs.json.Json
import uk.gov.hmrc.test.api.testdata.BankAccounts

class BankAccountInsightsSpec extends BaseSpec with BeforeAndAfterEach with BeforeAndAfterAll {

  val riskyBankAccount     = BankAccounts.RISKY_ACCOUNT
  val unknownBankAccount   = BankAccounts.UNKNOWN_ACCOUNT
  val graphOnlyBankAccount = BankAccounts.RISKY_ACCOUNT_NOT_IN_IPP

  val invalidPayload          = "{}"
  val invalidInsightsEndpoint = s"$baseUrl/check/invalid-endpoint"

  override def beforeEach(): Unit =
    clearGraphData()

  override def afterEach(): Unit = {
    clearGraphData()
    super.afterAll()
  }

  Feature("[BAI-1] - Bank Account Insights - Gateway risk score with graph data") {
    Scenario("[BAI.1.1] - Watchlisted bank account with graph data returns a risk score of 100") {
      Given("the graph database has been cleared")

      When(s"I add the bank account '${riskyBankAccount.attributeId}' to the graph database")
      createGraphData(
        0,
        riskyBankAccount.attributeId,
        vertexType = "bank_account",
        hopsToClosestRisky = 0,
        batchInsertSize = 1000
      )

      And("I check the watchlisted bank account with includeGraphInsights set to true")

      Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST and graph data is included")
      validateFraudulentGraphBankAccountPayload(
        riskyBankAccount.sortCode,
        riskyBankAccount.accountNumber,
        isOnWatchlist = true
      )
    }
    Scenario("[BAI.1.2] - Bank account does not exist in the graph database") {
      Given("the graph database has been cleared")

      When(s"I check the bank account '${unknownBankAccount.attributeId}'")

      Then(
        "the response should indicate that the bank account is not on the risk list"
      )
      validateSafeBankAccountPayload(unknownBankAccount.sortCode, unknownBankAccount.accountNumber)
    }
    Scenario("[BAI.1.3] - Non-watchlisted bank account marked as fraud in the graph returns a risk score of 100") {
      Given("a bank account that is not on the watchlist and is marked as fraud in the graph")
      createGraphData(
        0,
        unknownBankAccount.attributeId,
        hopsToClosestRisky = 0,
        batchInsertSize = 1000
      )

      When("I check the bank account with includeGraphInsights set to true")

      Then("the risk score is 100 with the graph explanation and graph data is included")
      validateFraudulentGraphBankAccountPayload(
        unknownBankAccount.sortCode,
        unknownBankAccount.accountNumber,
        isOnWatchlist = false
      )
    }
    Scenario("[BAI.1.4] - Non-watchlisted bank account one hop from fraud returns an intermediate risk score") {
      Given("a non-watchlisted bank account connected to a fraudulent device in the graph")
      createGraphDataFromRequest(
        Json.stringify(
          Json.obj(
            "randomEntriesToGenerate" -> 0,
            "batchInsertSize"         -> 101,
            "vertexRecords"           -> Seq(
              Json.obj(
                "vertexId"           -> 1,
                "attributeId"        -> unknownBankAccount.attributeId,
                "data"               -> "{}",
                "vertexType"         -> "bank_account",
                "hopsToClosestRisky" -> 1
              ),
              Json.obj(
                "vertexId"           -> 2,
                "attributeId"        -> "acceptance-test-fraudulent-device",
                "data"               -> "{}",
                "vertexType"         -> "device_id",
                "hopsToClosestRisky" -> 0
              )
            )
          )
        )
      )

      When("I check the bank account with includeGraphInsights set to true")
      val response = postCheckBankAccountInsightsRequest(
        unknownBankAccount.sortCode,
        unknownBankAccount.accountNumber,
        Some(true)
      )

      Then("the risk score is greater than 0 and less than 100 with graph details for one hop")
      assert(response.status == 200)
      val json      = Json.parse(response.body)
      val graphData = json \ "graphData"
      assert((json \ "riskScore").asOpt[Int].exists(score => score > 0 && score < 100))
      assert((graphData \ "hops").asOpt[Int].contains(1))
      assert((graphData \ "avgHops").asOpt[BigDecimal].exists(_ >= 0))
      val reasons   = (graphData \ "reasons").as[Seq[String]]
      assert(reasons.exists(_.contains(unknownBankAccount.attributeId)))
      assert((json \ "reason").asOpt[String].exists(reasons.contains))
    }
  }

  Feature("[BAI-3] - Bank Account Insights - Watchlist risk score") {
    Scenario("[BAI.3.1] - Bank account on the watchlist returns a score of 100") {
      Given("a bank account that is on the watchlist")

      When("I check the bank account without includeGraphInsights")

      Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST")
      validateWatchListedBankAccountPayload(riskyBankAccount.sortCode, riskyBankAccount.accountNumber)
    }
    Scenario("[BAI.3.2] - Bank account on the watchlist returns a score of 100 when includeGraphInsights is true") {
      Given("a bank account that is on the watchlist")

      When("I check the bank account with includeGraphInsights set to true")

      Then("the risk score is still 100 with reason ACCOUNT_ON_WATCH_LIST")
      validateWatchListedBankAccountPayload(
        graphOnlyBankAccount.sortCode,
        graphOnlyBankAccount.accountNumber,
        Some(true)
      )
    }
    Scenario("[BAI.3.3] - Bank account not on the watchlist returns a score of 0 when includeGraphInsights is false") {
      Given("a bank account that is not on the watchlist and is marked as fraud in the graph")
      createGraphData(
        0,
        unknownBankAccount.attributeId,
        hopsToClosestRisky = 0,
        batchInsertSize = 1000
      )

      When("I check the bank account with includeGraphInsights set to false")

      Then("the risk score is 0 with reason ACCOUNT_NOT_ON_WATCH_LIST")
      validateSafeBankAccountPayload(unknownBankAccount.sortCode, unknownBankAccount.accountNumber, Some(false))
    }
    Scenario("[BAI.3.4] - Bank account not on the watchlist and not in the graph returns a score of 0") {
      Given("the graph database has been cleared")

      When("I check a bank account that is not on the watchlist with includeGraphInsights set to true")
      val response = postCheckBankAccountInsightsRequest(
        unknownBankAccount.sortCode,
        unknownBankAccount.accountNumber,
        Some(true)
      )

      Then("the risk score is 0 with reason There is no data for BANK_ACCOUNT in the database.")
      assert(response.status == 200)
      val json = Json.parse(response.body)
      assert((json \ "riskScore").asOpt[Int].contains(0))
      assert((json \ "reason").asOpt[String].contains("There is no data for BANK_ACCOUNT in the database."))
    }
  }

  Feature("[BAI-2] - Bank Account Insights - Invalid check requests") {
    Scenario("[EI.2.1] - POST to check/insights with invalid payload and return a 400 HTTP response") {
      Given("an invalid check request")

      When("a POST to check/insights endpoint with an invalid payload")
      val response = postInvalidPayloadRequest(invalidPayload)

      Then("a 400 HTTP response is returned")
      assert(response.status == 400)
      val json = Json.parse(response.body)
      assert((json \ "/sortCode").asOpt[Seq[String]].contains(Seq("error.path.missing")))
      assert((json \ "/accountNumber").asOpt[Seq[String]].contains(Seq("error.path.missing")))
    }
    Scenario("[EI.2.2] - POST to check/insights endpoint with an invalid endpoint and return a 404 HTTP response") {
      Given("a request to an invalid endpoint")

      When("a POST request is sent via an invalid endpoint")
      val response = postInvalidEndpoint(invalidInsightsEndpoint)

      Then("a 404 HTTP response is returned")
      assert(response.status == 404)
      assert(response.body.contains("URI not found"))
    }
  }
}
