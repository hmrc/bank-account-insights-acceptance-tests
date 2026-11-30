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

import play.api.libs.json.Json
import uk.gov.hmrc.test.api.conf.TestConfiguration
import uk.gov.hmrc.test.api.testdata.ApiErrors.UNAUTHORISED
import uk.gov.hmrc.test.api.testdata.BankAccounts.RISKY_ACCOUNT

class BankAccountGatewaySpec extends BaseSpec {

  Feature("[BAG-1] - Bank account gateway identifying headers") {
    Scenario("[BAG.1.1] - Accept multiple User-Agent headers") {
      Given("a watchlisted bank account and multiple allowed User-Agent headers")

      When("I check the bank account through the gateway")
      val response = postBankAccountRequest(
        checkInsightsEndpoint,
        RISKY_ACCOUNT,
        "User-Agent" -> "bank-account-gateway",
        "User-Agent" -> TestConfiguration.userAgent
      )

      Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST")
      validateBankAccountRiskResponse(response, 100, "ACCOUNT_ON_WATCH_LIST")
    }

    Scenario("[BAG.1.2] - Accept multiple User-Agent values in one header") {
      Given("a watchlisted bank account and comma-separated allowed User-Agent values")

      When("I check the bank account through the gateway")
      val response = postBankAccountRequest(
        checkInsightsEndpoint,
        RISKY_ACCOUNT,
        "User-Agent" -> s"bank-account-gateway,${TestConfiguration.userAgent}"
      )

      Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST")
      validateBankAccountRiskResponse(response, 100, "ACCOUNT_ON_WATCH_LIST")
    }

    Scenario("[BAG.1.3] - Accept a valid OriginatorId header") {
      Given("a watchlisted bank account and an allowed OriginatorId without an allowed User-Agent")

      When("I check the bank account through the gateway")
      val response = postBankAccountRequest(
        checkInsightsEndpoint,
        RISKY_ACCOUNT,
        "OriginatorId" -> "bank-account-gateway"
      )

      Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST")
      validateBankAccountRiskResponse(response, 100, "ACCOUNT_ON_WATCH_LIST")
    }

    Scenario("[BAG.1.4] - Reject a request without allowed identifying headers") {
      Given("a watchlisted bank account without an allowed User-Agent or OriginatorId")

      When("I check the bank account through the gateway")
      val response = postBankAccountRequest(checkInsightsEndpoint, RISKY_ACCOUNT)

      Then("a 403 HTTP response is returned")
      assert(response.status == 403)
      val json = Json.parse(response.body)
      assert((json \ "code").asOpt[Int].contains(403))
      assert((json \ "description").asOpt[String].exists(_.contains(UNAUTHORISED)))
    }

    Scenario("[BAG.1.5] - Reject an invalid OriginatorId header") {
      Given("a watchlisted bank account and an invalid OriginatorId")

      When("I check the bank account through the gateway")
      val response = postBankAccountRequest(
        checkInsightsEndpoint,
        RISKY_ACCOUNT,
        "OriginatorId" -> "invalid-originator"
      )

      Then("a 403 HTTP response is returned")
      assert(response.status == 403)
      val json = Json.parse(response.body)
      assert((json \ "code").asOpt[Int].contains(403))
      assert((json \ "description").asOpt[String].exists(_.contains(UNAUTHORISED)))
      assert((json \ "description").asOpt[String].exists(_.contains("invalid-originator")))
    }
  }
}
