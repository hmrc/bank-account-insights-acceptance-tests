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

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.typesafe.config.ConfigFactory
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach, Suite}
import org.scalatest.concurrent.Eventually
import org.scalatest.time.{Seconds, Span}
import play.api.libs.json.{JsObject, JsValue, Json}
import uk.gov.hmrc.test.api.conf.TestConfiguration
import uk.gov.hmrc.test.api.testdata.BankAccounts.BankAccount

trait WireMockTrait extends BeforeAndAfterAll with BeforeAndAfterEach with Eventually {
  this: Suite =>

  private lazy val wireMockServer = new WireMockServer(
    wireMockConfig().port(ConfigFactory.load().getInt("mock.server.port"))
  )

  override def beforeAll(): Unit = {
    super.beforeAll()
    wireMockServer.start()
  }

  override def beforeEach(): Unit = {
    super.beforeEach()
    wireMockServer.resetAll()
    wireMockServer.stubFor(post(urlEqualTo("/write/audit")).willReturn(aResponse().withStatus(200)))
    wireMockServer.stubFor(post(urlEqualTo("/write/audit/merged")).willReturn(aResponse().withStatus(200)))
  }

  override def afterAll(): Unit =
    try wireMockServer.stop()
    finally super.afterAll()

  def verifyInsightsAudit(actual: JsValue, bankAccount: BankAccount): Unit =
    verifyLookupAudit(
      bankAccount,
      Json.obj(
        "correlationId" -> (actual \ "correlationId").as[String],
        "riskScore"     -> (actual \ "riskScore").as[Int],
        "reason"        -> (actual \ "reason").as[String]
      )
    )

  def verifyIppAudit(actual: JsValue, bankAccount: BankAccount): Unit =
    verifyLookupAudit(bankAccount, Json.obj("insights" -> (actual \ "insights").as[JsValue]))

  private def verifyLookupAudit(bankAccount: BankAccount, insights: JsObject): Unit = {
    val detail = Json.obj(
      "sortCode"      -> bankAccount.sortCode,
      "accountNumber" -> bankAccount.accountNumber,
      "userAgent"     -> TestConfiguration.userAgent
    ) ++ insights

    eventually(timeout(Span(5, Seconds))) {
      wireMockServer.verify(
        postRequestedFor(urlEqualTo("/write/audit"))
          .withRequestBody(matchingJsonPath("$.auditSource", equalTo(TestConfiguration.expectedServiceName)))
          .withRequestBody(matchingJsonPath("$.auditType", equalTo("BankAccountInsightsLookup")))
          .withRequestBody(matchingJsonPath("$.detail", equalToJson(Json.stringify(detail), false, true)))
      )
    }
  }
}
