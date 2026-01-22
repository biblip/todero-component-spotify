package com.social100.todero.component.spotify;

import com.social100.processor.AIAController;
import com.social100.processor.Action;

import com.social100.todero.common.aiatpio.AiatpIO;
import com.social100.todero.common.command.CommandContext;
import com.social100.todero.common.config.ServerType;
import com.social100.todero.common.storage.Storage;
import com.social100.todero.component.spotify.core.SpotifyCommandService;
import com.social100.todero.component.spotify.core.SpotifyConfig;
import com.social100.todero.component.spotify.core.SpotifyPkceService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static com.social100.todero.common.config.Util.parseDotenv;

@AIAController(name = "com.shellaia.verbatim.component.spotify",
    type = ServerType.AIA,
    visible = true,
    description = "description")
public class SpotifyComponent {
  final SpotifyPkceService spotifyPkceService;
  final SpotifyCommandService spotifyCommandService;

  public SpotifyComponent(Storage storage) {
    Map<String, String> env;
    try {
      byte[] envBytes = storage.readFile(".env");
      env = parseDotenv(envBytes);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }

    SpotifyConfig spotifyConfig = SpotifyConfig.builder()
        .clientId(env.get("SPOTIFY_CLIENT_ID"))
        .redirectUrl(env.get("SPOTIFY_REDIRECT_URI"))
        .deviceId(env.get("SPOTIFY_DEVICE_ID"))
        .build();
    spotifyPkceService = new SpotifyPkceService(spotifyConfig, storage);
    spotifyCommandService = new SpotifyCommandService(spotifyPkceService, null);
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "move",
      description = "Moves the playback to the specified time. Usage: move <HH:MM:SS|MM:SS|SS>")
  public Boolean moveCommand(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String moveTo = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);
    if (moveTo == null || moveTo.isEmpty()) {
      context.response("Error: Please specify the time to move to. Usage: move <time>");
      return true;
    }
    context.response(this.spotifyCommandService.move(moveTo));
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "mute",
      description = "Toggles the mute state of the playback if valid media is loaded.")
  public Boolean muteCommand(CommandContext context) {
    context.response(this.spotifyCommandService.muteToggle());
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "pause",
      description = "Pauses the playback if it is currently playing.")
  public Boolean pauseCommand(CommandContext context) {
    context.response(this.spotifyCommandService.pause());
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "play",
      description = "Plays the specified media file. If no file is specified, resumes the current one. Usage: play [media]")
  public Boolean playCommand(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String mediaPathToPlay = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);
    context.response(this.spotifyCommandService.play(mediaPathToPlay));
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "skip",
      description = "Skips the playback forward or backward by the specified number of seconds. Usage: skip <+/-seconds>")
  public Boolean skipCommand(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String skipTimeString = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);
    if (skipTimeString == null || skipTimeString.isEmpty()) {
      context.response("Error: Please specify the number of seconds to skip. Usage: skip <+/-seconds>");
      return true;
    }
    int skipTime = Integer.parseInt(skipTimeString);
    context.response(this.spotifyCommandService.skipSeconds(skipTime));
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "status",
      description = "Displays the current status of Spotify's player. Use 'status all' for all media info available.")
  public Boolean statusCommand(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String parameter = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);
    boolean all = ("all".equalsIgnoreCase(parameter));
    context.response(this.spotifyCommandService.status(all));
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "stop",
      description = "Stops the playback if it is currently active.")
  public Boolean stopCommand(CommandContext context) {
    context.response(this.spotifyCommandService.stop());
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "volume",
      description = "Sets the volume to a specified level between 0 and 150. Usage: volume <level>")
  public Boolean volumeCommand(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String volumeString = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);
    if (volumeString == null || volumeString.isEmpty()) {
      context.response("No volume level provided. Please specify a volume level between 0 and 150.");
      return true;
    }
    int volume = Integer.parseInt(volumeString);
    context.response(this.spotifyCommandService.volume(volume));
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "volume-down",
      description = "Decreases the volume by 5 units.")
  public Boolean volumeDownCommand(CommandContext context) {
    context.response(this.spotifyCommandService.volumeDown());
    return true;
  }

  @Action(group = SpotifyCommandService.MAIN_GROUP,
      command = "volume-up",
      description = "Increases the volume by 5 units.")
  public Boolean volumeUpCommand(CommandContext context) {
    context.response(this.spotifyCommandService.volumeUp());
    return true;
  }

  /*@Action(group = SpotifyCommandService.PLAYLIST_GROUP,
          command = "playlist-add",
          description = "Adds the specified media file to the playlist. Usage: add-playlist [media]")
  public Boolean playlistAdd(CommandContext context) {
    AiatpIO.HttpRequest httpRequest = context.getHttpRequest();
    final String mediaToAdd = AiatpIO.bodyToString(httpRequest.body(), StandardCharsets.UTF_8);
      if (mediaToAdd == null || mediaToAdd.isEmpty()) {
        context.reply("media to add missing");
        return true;
      }
      context.reply(this.spotifyCommandService.playlistAdd(mediaToAdd));
      return true;
  }*/

  @Action(group = SpotifyCommandService.PLAYLIST_GROUP,
      command = "playlist-remove",
      description = "Remove current paying media from the playlist Usage: playlist-remove, if there is no current media playing then does nothing")
  public Boolean playlistRemove(CommandContext context) {
    context.response(this.spotifyCommandService.playlistRemoveCurrentIfFromPlaylist());
    return true;
  }

  @Action(group = SpotifyCommandService.PLAYLIST_GROUP,
      command = "playlist-next",
      description = "Play the next media in the playlist. Usage: playlist-next")
  public Boolean playlistNext(CommandContext context) {
    context.response(this.spotifyCommandService.playlistNext());
    return true;
  }
/*
    @Action(group = SpotifyCommandService.PLAYLIST_GROUP,
            command = "playlist-list",
            description = "Inform the user of the playlist items and which is the current item. Usage: playlist-list")
    public Boolean playlistList(CommandContext context) {
        context.respond(this.spotifyCommandService.playlistList());
        return true;
    }*/
}
