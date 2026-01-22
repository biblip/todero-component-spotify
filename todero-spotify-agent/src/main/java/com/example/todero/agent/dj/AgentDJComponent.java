package com.example.todero.agent.dj;

import com.social100.processor.AIAController;
import com.social100.processor.Action;
import com.social100.todero.common.ai.action.AgentResponse;
import com.social100.todero.common.ai.action.CommandAgentResponse;
import com.social100.todero.common.ai.agent.Agent;
import com.social100.todero.common.ai.agent.AgentContext;
import com.social100.todero.common.ai.agent.AgentDefinition;
import com.social100.todero.common.ai.agent.AgentPrompt;
import com.social100.todero.common.ai.llm.LLMClient;
import com.social100.todero.common.ai.llm.OpenAiLLM;
import com.social100.todero.common.aiatpio.AiatpIO;
import com.social100.todero.common.command.CommandContext;
import com.social100.todero.common.config.ServerType;
import com.social100.todero.common.lineparser.LineParserUtil;
import com.social100.todero.common.storage.Storage;
import com.social100.todero.processor.EventDefinition;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static com.social100.todero.common.config.Util.parseDotenv;

@AIAController(name = "com.shellaia.verbatim.agent.dj",
    type = ServerType.AI,
    visible = true,
    description = "Simple Agent Demo",
    events = AgentDJComponent.SimpleEvent.class)
public class AgentDJComponent {
  final static String MAIN_GROUP = "Main";
  final AgentDefinition agentDefinition;
  final String openApiKey;
  private CommandContext globalContext = null;

  public AgentDJComponent(Storage storage) {
    String openApiKeyTemp;
    agentDefinition = AgentDefinition.builder()
        .name("DJ Agent")
        .role("Assistant")
        .description("handle a music playback system")
        // openai models
        //.model("gpt-5.2")
        //.model("gpt-5.1")
        //.model("gpt-5-mini")
        //.model("gpt-5-nano")
        .model("gpt-4.1-mini")
        //.model("gpt-4.1-nano")
        // ollama models
        //.model("qwen3:4b")
        //.model("gemma3:4b")
        //.model("gemma3:12b")
        .systemPrompt(loadSystemPrompt("prompts/default-system-prompt.md"))
        .build();

    agentDefinition.setMetadata("region", "US");

    try {
      byte[] envBytes = storage.readFile(".env");
      Map<String, String> env = parseDotenv(envBytes);
      openApiKeyTemp = env.getOrDefault("OPENAI_API_KEY", "openai_api_key_value");
    } catch (IOException e) {
      openApiKeyTemp = "openai_api_key_value";
    }
    this.openApiKey = openApiKeyTemp;
  }

  private static String loadSystemPrompt(String resourcePath) {
    try (InputStream in = AgentDJComponent.class.getClassLoader().getResourceAsStream(resourcePath)) {
      if (in == null) {
        throw new RuntimeException("Missing system prompt resource: " + resourcePath);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new RuntimeException("Failed to read system prompt: " + resourcePath, e);
    }
  }

  @Action(group = MAIN_GROUP,
      command = "process",
      description = "Send a prompt to the agent to process it")
  public Boolean agentProcess(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String prompt = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);

    AgentContext agentContext = new AgentContext();

    // Agent 1: Planner (e.g. decomposes task)
    //LLMClient llm = new OllamaLLM("http://127.0.0.1:11434", agentDefinition.getModel());
    LLMClient llm = new OpenAiLLM(this.openApiKey, agentDefinition.getModel());

    Agent planner = new Agent(agentDefinition);

    AgentPrompt agentPrompt = new AgentPrompt(prompt);

    try {
      CommandAgentResponse ss = (CommandAgentResponse) planner.process(llm, agentPrompt, agentContext);
      String action = ss.getAction();
      if (action != null) {
        LineParserUtil.ParsedLine parsedLine = LineParserUtil.parse(action);
        String command = parsedLine.first;
        String newRemaining = parsedLine.second + (parsedLine.remaining == null ? "" : " " + parsedLine.remaining);

        CommandContext internalContext = CommandContext.builder()
            .httpRequest(AiatpIO.HttpRequest.newBuilder("ACTION","/com.shellaia.verbatim.component.spotify/" + command)
                .body(AiatpIO.Body.ofString(newRemaining, StandardCharsets.UTF_8))
                .build())
            .consumer(response -> {
              System.out.println(AiatpIO.bodyToString(response.body(), Charset.defaultCharset()));
              String wrapped = wrapResponseAsJson(response, ss);
              AiatpIO.HttpResponse wrappedResponse = context.response(response.status())
                  .setHeader("Content-Type", "application/json; charset=utf-8")
                  .body(AiatpIO.Body.ofString(wrapped, StandardCharsets.UTF_8))
                  .build();
              context.response(wrappedResponse);
            })
            .build();

        if ("none".compareToIgnoreCase(action) == 0) {
          internalContext.response("");
        } else {
          context.execute("com.shellaia.verbatim.component.spotify", command, internalContext);
        }
      }

    } catch (Exception e) {
      throw new RuntimeException(e);
    }

    return true;
  }

  private static String wrapResponseAsJson(AiatpIO.HttpResponse response, AgentResponse agentResponse) {
    byte[] bodyBytes = readBodyBytes(response);
    String bodyText = new String(bodyBytes, StandardCharsets.UTF_8);

    StringBuilder json = new StringBuilder(256);
    json.append('{');
    json.append("\"request\":\"").append(agentResponse.getRequest()).append("\",");
    json.append("\"action\":\"").append(agentResponse.getAction()).append("\",");
    json.append("\"user\":\"").append(agentResponse.getUser()).append("\",");
    json.append("\"html\":\"").append(agentResponse.getHtml()).append("\",");
    json.append("\"component\":").append(quoteJson(bodyText));
    json.append('}');
    return json.toString();
  }

  private static byte[] readBodyBytes(AiatpIO.HttpResponse response) {
    try (InputStream in = response.body().openStream();
         ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] buf = new byte[4096];
      int read;
      while ((read = in.read(buf)) != -1) {
        out.write(buf, 0, read);
      }
      return out.toByteArray();
    } catch (IOException e) {
      return ("{\"error\":\"body_read_failed\",\"message\":" + quoteJson(e.getMessage()) + "}")
          .getBytes(StandardCharsets.UTF_8);
    }
  }

  private static String quoteJson(String value) {
    if (value == null) {
      return "null";
    }
    StringBuilder out = new StringBuilder(value.length() + 2);
    out.append('"');
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '"':
          out.append("\\\"");
          break;
        case '\\':
          out.append("\\\\");
          break;
        case '\b':
          out.append("\\b");
          break;
        case '\f':
          out.append("\\f");
          break;
        case '\n':
          out.append("\\n");
          break;
        case '\r':
          out.append("\\r");
          break;
        case '\t':
          out.append("\\t");
          break;
        default:
          if (c < 0x20) {
            out.append(String.format("\\u%04x", (int) c));
          } else {
            out.append(c);
          }
      }
    }
    out.append('"');
    return out.toString();
  }

  public enum SimpleEvent implements EventDefinition {
    SIMPLE_EVENT("A event to demo"),
    OTHER_EVENT("Other event to demo");

    private final String description;

    SimpleEvent(String description) {
      this.description = description;
    }

    @Override
    public String getDescription() {
      return description;
    }
  }
}
