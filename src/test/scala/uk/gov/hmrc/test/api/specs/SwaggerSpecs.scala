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

import com.fasterxml.jackson.annotation.JsonInclude.Include
import com.fasterxml.jackson.databind.{JsonNode, ObjectMapper}
import io.swagger.v3.oas.models.{OpenAPI, Operation}
import io.swagger.v3.oas.models.media.MediaType
import io.swagger.v3.parser.OpenAPIV3Parser
import io.swagger.v3.parser.core.models.ParseOptions
import org.openapi4j.schema.validator.ValidationData
import org.openapi4j.schema.validator.v3.SchemaValidator
import uk.gov.hmrc.test.api.conf.TestConfiguration

import scala.concurrent.Await
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

class SwaggerSpecs extends BaseSpec {

  private val mapper          = new ObjectMapper().setDefaultPropertyInclusion(Include.NON_NULL)
  private val applicationJson = "application/json"
  private val parseOptions    = new ParseOptions()
  parseOptions.setResolve(true)
  parseOptions.setResolveFully(true)

  private val specifications = Seq(
    ("gateway", TestConfiguration.url("bank-account-gateway"), "/api/conf/1.0/application.yaml"),
    ("IPP", ippProxyUrl, "/test-only/open-api/ipp")
  )

  specifications.foreach { case (name, host, documentPath) =>
    Feature(s"Validate the $name OpenAPI specification") {
      Scenario(s"Parse the $name OpenAPI specification without errors") {
        Given(s"the $name service exposes its OpenAPI document")

        When("I parse and resolve the document")
        val result = new OpenAPIV3Parser().readLocation(s"$host$documentPath", null, parseOptions)

        Then("the document is valid")
        assert(result.getMessages.isEmpty, result.getMessages.toString)
        assert(result.getOpenAPI != null)
      }

      Scenario(s"Validate the $name request and response examples against their schemas") {
        Given(s"the $name OpenAPI specification")
        val openApi = readSpecification(s"$host$documentPath")

        When("I validate the documented JSON examples")
        operations(openApi).foreach { case (path, verb, operation) =>
          withClue(s"$verb $path request examples: ") {
            val request         = requestMediaType(operation)
            val requestExamples = examples(request)
            assert(requestExamples.nonEmpty)
            requestExamples.foreach(validateExample(request, _))
          }
          operation.getResponses.asScala.foreach { case (status, response) =>
            Option(response.getContent).flatMap(content => Option(content.get(applicationJson))).foreach { mediaType =>
              withClue(s"$verb $path $status response examples: ") {
                val responseExamples = examples(mediaType)
                assert(responseExamples.nonEmpty)
                responseExamples.foreach(validateExample(mediaType, _))
              }
            }
          }
        }

        Then("all examples match their declared schemas")
      }

      Scenario(s"Validate live $name responses for the documented request examples") {
        Given(s"the $name OpenAPI specification and running services")
        val openApi = readSpecification(s"$host$documentPath")

        When("I send each documented request example")
        operations(openApi).foreach { case (path, verb, operation) =>
          val requestExamples = examples(requestMediaType(operation))
          assert(requestExamples.nonEmpty, s"No request examples for $verb $path")
          requestExamples.foreach { example =>
            withClue(s"$verb $path: ") {
              val headers            = Seq("Content-Type" -> applicationJson, "User-Agent" -> TestConfiguration.userAgent)
              val response           = verb match {
                case "GET"  => Await.result(get(s"$host$path", headers *), 10.seconds)
                case "POST" =>
                  Await.result(post(s"$host$path", mapper.writeValueAsString(example), headers *), 10.seconds)
              }
              val documentedResponse = Option(operation.getResponses.get(response.status.toString))
              assert(documentedResponse.isDefined, s"Undocumented status ${response.status}: ${response.body}")
              val mediaType          =
                Option(documentedResponse.get.getContent).flatMap(content => Option(content.get(applicationJson)))
              assert(mediaType.isDefined, s"No JSON response schema for status ${response.status}")
              validateExample(mediaType.get, mapper.readTree(response.body))
            }
          }
        }

        Then("every response matches its documented status and schema")
      }
    }
  }

  private def readSpecification(url: String): OpenAPI = {
    val result = new OpenAPIV3Parser().readLocation(url, null, parseOptions)
    assert(result.getMessages.isEmpty, result.getMessages.toString)
    assert(result.getOpenAPI != null)
    result.getOpenAPI
  }

  private def operations(openApi: OpenAPI): Seq[(String, String, Operation)] = {
    val result = openApi.getPaths.asScala.toSeq
      .filterNot { case (path, _) => Set("/verify/personal", "/verify/business").contains(path) }
      .flatMap { case (path, item) =>
        Option(item.getGet).map(operation => (path, "GET", operation)).toSeq ++
          Option(item.getPost).map(operation => (path, "POST", operation)).toSeq
      }
    assert(result.nonEmpty, "No supported API operations found in the specification")
    result
  }

  private def requestMediaType(operation: Operation): MediaType = {
    val mediaType = Option(operation.getRequestBody)
      .flatMap(body => Option(body.getContent))
      .flatMap(content => Option(content.get(applicationJson)))
    assert(mediaType.isDefined, "Missing JSON request schema")
    mediaType.get
  }

  private def examples(mediaType: MediaType): Seq[JsonNode] = {
    val values = Option(mediaType.getExample).toSeq ++
      Option(mediaType.getExamples).toSeq.flatMap(_.values().asScala).map(_.getValue) ++
      Option(mediaType.getSchema.getExample).toSeq ++
      Option(mediaType.getSchema.getExamples).toSeq.flatMap(_.asScala)
    values.map(value => mapper.readTree(mapper.writeValueAsString(value)))
  }

  private def validateExample(mediaType: MediaType, example: JsonNode): Unit = {
    val schema     = mapper.readTree(mapper.writeValueAsString(mediaType.getSchema))
    val validator  = new SchemaValidator(null, schema)
    val validation = new ValidationData()
    validator.validate(example, validation)
    assert(validation.isValid, validation.results().toString)
  }
}
