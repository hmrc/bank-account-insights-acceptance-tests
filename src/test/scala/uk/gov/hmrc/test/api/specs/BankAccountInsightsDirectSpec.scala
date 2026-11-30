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

import uk.gov.hmrc.test.api.testdata.BankAccounts.{RISKY_ACCOUNT, UNKNOWN_ACCOUNT}

class BankAccountInsightsDirectSpec extends BaseSpec with WireMockTrait {

  val checkAccountURL = s"$ippDirectUrl/check/insights"

  Feature("[BAID-1] - Check the bank account insights API directly") {
    Scenario("[BAID.1.1] - Get risk information and an audit event for a watchlisted bank account") {
      Given("a bank account that is on the watchlist")

      When("I use the direct check insights API")
      val response = postBankAccountRequest(checkAccountURL, RISKY_ACCOUNT, directRequestHeaders *)

      Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST and the lookup is audited")
      val actual = validateBankAccountRiskResponse(response, 100, "ACCOUNT_ON_WATCH_LIST")
      verifyInsightsAudit(actual, RISKY_ACCOUNT)
    }

    Scenario("[BAID.1.2] - Get risk information and an audit event for an unknown bank account") {
      Given("a bank account that is not on the watchlist")

      When("I use the direct check insights API")
      val response = postBankAccountRequest(checkAccountURL, UNKNOWN_ACCOUNT, directRequestHeaders *)

      Then("the risk score is 0 with reason ACCOUNT_NOT_ON_WATCH_LIST and the lookup is audited")
      val actual = validateBankAccountRiskResponse(response, 0, "ACCOUNT_NOT_ON_WATCH_LIST")
      verifyInsightsAudit(actual, UNKNOWN_ACCOUNT)
    }
  }
}
